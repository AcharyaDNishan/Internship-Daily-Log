// Receives signed payment provider webhooks.
//
// The provider signs "<timestamp>.<raw body>" with HMAC-SHA256 and sends:
//   x-payment-timestamp: <unix seconds>
//   x-payment-signature: sha256=<hex>
// Old timestamps (more than 5 minutes away) are rejected. After the signature
// check, the event is applied through public.apply_payment_webhook with the
// service key; that SQL function checks the amount and stores each event id
// once, so a repeated delivery is safe.
//
// Required Edge Function secret: PAYMENT_WEBHOOK_SECRET.

interface PaymentEvent {
  event_id: string
  type: "payment.paid" | "payment.failed" | "payment.refunded"
  payment_id?: string
  provider_payment_id?: string
  amount: number
  currency?: string
  refund_id?: string
  failure_reason?: string
}

const MAX_BODY_BYTES = 64 * 1024
const MAX_CLOCK_SKEW_SECONDS = 300
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
const EVENT_ID_RE = /^[A-Za-z0-9_.:-]{3,128}$/
const PROVIDER_ID_RE = /^[A-Za-z0-9_.:-]{1,128}$/
const CONTROL_RE = /[\u0000-\u001f\u007f]/

function supabaseConfig(): { url: string; key: string; keys: string[] } {
  const url = Deno.env.get("SUPABASE_URL") ?? ""
  const keys: string[] = []
  try {
    const secretKeys = JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") ?? "{}")
    for (const value of Object.values(secretKeys)) {
      if (typeof value === "string" && value) keys.push(value)
    }
  } catch {
    // Use the legacy service role key below when the JSON is missing.
  }
  const legacy = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? ""
  if (legacy) keys.push(legacy)
  return { url, key: keys[0] ?? "", keys }
}

function hexToBytes(hex: string): Uint8Array | null {
  if (!/^[0-9a-fA-F]+$/.test(hex) || hex.length % 2 !== 0) return null
  const bytes = new Uint8Array(hex.length / 2)
  for (let i = 0; i < bytes.length; i++) {
    bytes[i] = parseInt(hex.slice(i * 2, i * 2 + 2), 16)
  }
  return bytes
}

async function signatureIsValid(
  secret: string,
  timestamp: string,
  rawBody: string,
  signatureHeader: string,
): Promise<boolean> {
  const timestampNumber = Number(timestamp)
  if (!Number.isInteger(timestampNumber) || timestampNumber <= 0) return false
  const nowSeconds = Math.floor(Date.now() / 1000)
  if (Math.abs(nowSeconds - timestampNumber) > MAX_CLOCK_SKEW_SECONDS) return false

  const provided = signatureHeader.trim().replace(/^sha256=/i, "")
  const signature = hexToBytes(provided)
  if (!signature || signature.length !== 32) return false

  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["verify"],
  )
  return crypto.subtle.verify(
    "HMAC",
    key,
    signature,
    new TextEncoder().encode(`${timestamp}.${rawBody}`),
  )
}

function validEvent(value: unknown): value is PaymentEvent {
  if (typeof value !== "object" || value === null || Array.isArray(value)) return false
  const event = value as Record<string, unknown>
  if (typeof event.event_id !== "string" || !EVENT_ID_RE.test(event.event_id)) return false
  if (
    event.type !== "payment.paid" &&
    event.type !== "payment.failed" &&
    event.type !== "payment.refunded"
  ) {
    return false
  }
  if (typeof event.amount !== "number" || !Number.isFinite(event.amount) || event.amount < 0) {
    return false
  }
  if (event.payment_id !== undefined && (typeof event.payment_id !== "string" || !UUID_RE.test(event.payment_id))) {
    return false
  }
  if (
    event.provider_payment_id !== undefined &&
    (typeof event.provider_payment_id !== "string" || !PROVIDER_ID_RE.test(event.provider_payment_id))
  ) {
    return false
  }
  if (!event.payment_id && !event.provider_payment_id) return false
  if (
    event.currency !== undefined &&
    (typeof event.currency !== "string" || event.currency.toUpperCase() !== "NPR")
  ) {
    return false
  }
  for (const key of ["refund_id", "failure_reason"] as const) {
    const field = event[key]
    if (field !== undefined && (typeof field !== "string" || field.length > 128 || CONTROL_RE.test(field))) {
      return false
    }
  }
  return true
}

async function callRpc(
  config: { url: string; key: string },
  name: string,
  body: Record<string, unknown>,
): Promise<Record<string, unknown> | null> {
  const response = await fetch(`${config.url}/rest/v1/rpc/${name}`, {
    method: "POST",
    headers: {
      apikey: config.key,
      authorization: `Bearer ${config.key}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(body),
  })
  if (!response.ok) return null
  const rows = (await response.json()) as Record<string, unknown>[]
  return rows[0] ?? null
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return new Response("Method not allowed", { status: 405 })
  const { url, key } = supabaseConfig()
  if (!url || !key) return new Response("Supabase keys are missing", { status: 500 })
  if (!url.startsWith("https://")) {
    return new Response("Supabase URL must use HTTPS", { status: 500 })
  }
  const secret = (Deno.env.get("PAYMENT_WEBHOOK_SECRET") ?? "").trim()
  if (!secret) return new Response("Webhook secret is missing", { status: 500 })

  const contentLength = Number(req.headers.get("content-length") ?? "0")
  if (!Number.isFinite(contentLength) || contentLength > MAX_BODY_BYTES) {
    return new Response("Payload too large", { status: 413 })
  }

  let rawBody: string
  try {
    rawBody = await req.text()
  } catch {
    return new Response("Bad request body", { status: 400 })
  }
  if (new TextEncoder().encode(rawBody).length > MAX_BODY_BYTES) {
    return new Response("Payload too large", { status: 413 })
  }

  const timestamp = req.headers.get("x-payment-timestamp") ?? ""
  const signature = req.headers.get("x-payment-signature") ?? ""
  let valid = false
  try {
    valid = await signatureIsValid(secret, timestamp, rawBody, signature)
  } catch {
    valid = false
  }
  if (!valid) {
    return Response.json({ ok: false, error: "Invalid webhook signature." }, { status: 401 })
  }

  let parsed: unknown
  try {
    parsed = JSON.parse(rawBody)
  } catch {
    return new Response("Bad JSON", { status: 400 })
  }
  if (!validEvent(parsed)) {
    return Response.json({ ok: false, error: "Invalid payment event." }, { status: 400 })
  }
  const event = parsed

  const result = await callRpc({ url, key }, "apply_payment_webhook", {
    p_event_id: event.event_id,
    p_event_type: event.type,
    p_payment_id: event.payment_id ?? null,
    p_provider_payment_id: event.provider_payment_id ?? "",
    p_amount: event.amount,
    p_currency: event.currency ?? "NPR",
    p_refund_id: event.refund_id ?? "",
    p_failure_reason: event.failure_reason ?? "",
  })
  if (!result) {
    return Response.json({ ok: false, error: "Payment event was rejected." }, { status: 400 })
  }

  return Response.json({
    ok: true,
    payment_id: result.payment_id,
    status: result.status,
    order_id: result.order_id,
    order_status: result.order_status,
  })
})
