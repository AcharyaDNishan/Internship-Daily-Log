// Admin refund endpoint.
//
// The app sends POST JSON { admin_id, payment_id } with its session token in
// x-app-access-token. The database RPCs check that token and the admin role.
// If a payment provider refund URL is configured, this function calls it and
// then closes the payment and order; if the provider call fails, the payment
// goes back to PAID so it can be retried. A MANUAL/BANK_QR payment can be
// closed directly when no provider URL is configured.
//
// Required Edge Function secrets:
//   PAYMENT_PROVIDER_REFUND_URL, PAYMENT_PROVIDER_API_KEY (optional for manual).

const MAX_BODY_BYTES = 16 * 1024
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

function supabaseConfig(): { url: string; key: string } {
  const url = Deno.env.get("SUPABASE_URL") ?? ""
  let key = ""
  try {
    const secretKeys = JSON.parse(Deno.env.get("SUPABASE_SECRET_KEYS") ?? "{}")
    for (const value of Object.values(secretKeys)) {
      if (typeof value === "string" && value) {
        key = value
        break
      }
    }
  } catch {
    // Use the legacy service role key below when the JSON is missing.
  }
  if (!key) key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? ""
  return { url, key }
}

async function fetchWithTimeout(
  url: string,
  init: RequestInit,
  timeoutMs: number,
): Promise<Response> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeoutMs)
  try {
    return await fetch(url, { ...init, signal: controller.signal })
  } finally {
    clearTimeout(timer)
  }
}

async function callRpc(
  config: { url: string; key: string },
  token: string,
  name: string,
  body: Record<string, unknown>,
): Promise<{ ok: boolean; row: Record<string, unknown> | null }> {
  try {
    const response = await fetchWithTimeout(
      `${config.url}/rest/v1/rpc/${name}`,
      {
        method: "POST",
        headers: {
          apikey: config.key,
          authorization: `Bearer ${config.key}`,
          "Content-Type": "application/json",
          "x-app-access-token": token,
        },
        body: JSON.stringify(body),
      },
      8000,
    )
    if (!response.ok) return { ok: false, row: null }
    const rows = (await response.json()) as Record<string, unknown>[]
    return { ok: true, row: rows[0] ?? null }
  } catch {
    return { ok: false, row: null }
  }
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return new Response("Method not allowed", { status: 405 })
  const { url, key } = supabaseConfig()
  if (!url || !key) return new Response("Supabase keys are missing", { status: 500 })
  if (!url.startsWith("https://")) {
    return new Response("Supabase URL must use HTTPS", { status: 500 })
  }
  const token = (req.headers.get("x-app-access-token") ?? "").trim()
  if (!token || token.length > 128) {
    return Response.json({ ok: false, error: "Please sign in again." }, { status: 401 })
  }

  const contentLength = Number(req.headers.get("content-length") ?? "0")
  if (!Number.isFinite(contentLength) || contentLength > MAX_BODY_BYTES) {
    return new Response("Payload too large", { status: 413 })
  }
  let payload: unknown
  try {
    const raw = await req.text()
    if (new TextEncoder().encode(raw).length > MAX_BODY_BYTES) {
      return new Response("Payload too large", { status: 413 })
    }
    payload = JSON.parse(raw)
  } catch {
    return new Response("Bad JSON", { status: 400 })
  }
  if (typeof payload !== "object" || payload === null || Array.isArray(payload)) {
    return new Response("Invalid request", { status: 400 })
  }
  const body = payload as Record<string, unknown>
  const adminId = typeof body.admin_id === "string" ? body.admin_id : ""
  const paymentId = typeof body.payment_id === "string" ? body.payment_id : ""
  if (!adminId || adminId.length > 128 || !UUID_RE.test(paymentId)) {
    return new Response("Invalid request", { status: 400 })
  }

  const started = await callRpc({ url, key }, token, "start_refund", {
    p_admin_id: adminId,
    p_payment_id: paymentId,
  })
  if (!started.ok || !started.row) {
    return Response.json({ ok: false, error: "The refund could not be started." }, { status: 403 })
  }
  const payment = started.row
  const status = String(payment.status ?? "")
  if (status === "REFUNDED") {
    return Response.json({ ok: true, payment_id: paymentId, status })
  }

  const provider = String(payment.provider ?? "MANUAL")
  const providerPaymentId = String(payment.provider_payment_id ?? "")
  const amount = Number(payment.amount ?? 0)
  const currency = String(payment.currency ?? "NPR")
  const refundUrl = (Deno.env.get("PAYMENT_PROVIDER_REFUND_URL") ?? "").trim()
  const refundKey = (Deno.env.get("PAYMENT_PROVIDER_API_KEY") ?? "").trim()

  let refundId = paymentId
  if (provider !== "MANUAL" && providerPaymentId) {
    if (!refundUrl || !refundKey) {
      await callRpc({ url, key }, token, "fail_refund", {
        p_admin_id: adminId,
        p_payment_id: paymentId,
        p_reason: "Refund provider is not configured.",
      })
      return Response.json(
        { ok: false, error: "The refund provider is not configured. The payment is still marked paid." },
        { status: 503 },
      )
    }
    if (!refundUrl.startsWith("https://")) {
      await callRpc({ url, key }, token, "fail_refund", {
        p_admin_id: adminId,
        p_payment_id: paymentId,
        p_reason: "Refund provider URL must use HTTPS.",
      })
      return Response.json(
        { ok: false, error: "The refund provider is not configured safely." },
        { status: 500 },
      )
    }
    let providerOk = false
    try {
      const response = await fetchWithTimeout(
        refundUrl,
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${refundKey}`,
            "Content-Type": "application/json",
            "Idempotency-Key": paymentId,
          },
          body: JSON.stringify({
            payment_id: paymentId,
            provider_payment_id: providerPaymentId,
            amount,
            currency,
            refund_id: paymentId,
          }),
        },
        12000,
      )
      if (response.ok) {
        providerOk = true
        try {
          const data = (await response.json()) as Record<string, unknown>
          const id = data.refund_id ?? data.id
          if (typeof id === "string" && id.length > 0 && id.length <= 128) {
            refundId = id
          }
        } catch {
          // A 2xx without JSON still means the refund was accepted.
        }
      }
    } catch {
      providerOk = false
    }
    if (!providerOk) {
      await callRpc({ url, key }, token, "fail_refund", {
        p_admin_id: adminId,
        p_payment_id: paymentId,
        p_reason: "Provider refund request failed.",
      })
      return Response.json(
        { ok: false, error: "The refund could not be completed. The payment is still marked paid." },
        { status: 502 },
      )
    }
  }

  const completed = await callRpc({ url, key }, token, "complete_refund", {
    p_admin_id: adminId,
    p_payment_id: paymentId,
    p_refund_id: refundId,
  })
  if (!completed.ok || !completed.row) {
    return Response.json({ ok: false, error: "The refund could not be saved." }, { status: 502 })
  }

  return Response.json({
    ok: true,
    payment_id: paymentId,
    status: completed.row.status,
  })
})
