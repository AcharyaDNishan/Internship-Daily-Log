// Sends an email for a new notification row.
//
// A Supabase Database Webhook calls this function on INSERT into
// public.notifications. It reads the stored notification, looks up the user's
// optional contact email, and posts to a Resend-compatible email API.
//
// Required Edge Function secrets (see .env.example):
//   EMAIL_API_URL (default https://api.resend.com/emails), EMAIL_API_KEY,
//   EMAIL_FROM. When they are missing, email is skipped and the app keeps working.

interface NotificationRecord {
  id?: string
  user_id?: string
  title?: string
  body?: string
}

const MAX_BODY_BYTES = 64 * 1024
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
const EMAIL_RE = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/
const CONTROL_RE = /[\u0000-\u001f\u007f]/

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value)
}

function safeText(value: unknown, maxLength: number, allowNewlines = false): boolean {
  if (typeof value !== "string" || value.length > maxLength) return false
  const checked = allowNewlines ? value.replace(/[\n\r\t]/g, "") : value
  return !CONTROL_RE.test(checked)
}

function validNotificationRecord(record: Record<string, unknown>): boolean {
  if (record.id !== undefined && (typeof record.id !== "string" || !UUID_RE.test(record.id))) {
    return false
  }
  return (
    (record.user_id === undefined || safeText(record.user_id, 128)) &&
    (record.title === undefined || safeText(record.title, 200)) &&
    (record.body === undefined || safeText(record.body, 1000, true))
  )
}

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

function clientIp(req: Request): string {
  // The proxy sets cf-connecting-ip itself; a client can send x-forwarded-for.
  const forwarded = (req.headers.get("x-forwarded-for") ?? "").split(",")[0].trim()
  const ip = (req.headers.get("cf-connecting-ip") ?? "").trim() ||
    forwarded ||
    (req.headers.get("x-real-ip") ?? "").trim()
  const clean = ip.replace(/[^\x20-\x7e]/g, "").slice(0, 128)
  return clean || "webhook"
}

async function rateLimit(
  config: { url: string; key: string },
  scope: string,
  identity: string,
  limit: number,
  windowSeconds: number,
): Promise<"ok" | "limited" | "error"> {
  try {
    const response = await fetch(`${config.url}/rest/v1/rpc/rate_limit_hit`, {
      method: "POST",
      headers: {
        apikey: config.key,
        authorization: `Bearer ${config.key}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        p_scope: scope,
        p_identity: identity,
        p_limit: limit,
        p_window_seconds: windowSeconds,
      }),
    })
    if (!response.ok) return "error"
    return (await response.json()) === true ? "ok" : "limited"
  } catch {
    return "error"
  }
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

Deno.serve(async (req) => {
  if (req.method !== "POST") return new Response("Method not allowed", { status: 405 })
  const { url, key, keys } = supabaseConfig()
  if (!url || !key) return new Response("Supabase keys are missing", { status: 500 })
  if (!url.startsWith("https://")) {
    return new Response("Supabase URL must use HTTPS", { status: 500 })
  }
  const auth = req.headers.get("authorization") ?? ""
  if (!keys.some((candidate) => auth === `Bearer ${candidate}`)) {
    return new Response("Unauthorized", { status: 401 })
  }

  const ipCheck = await rateLimit({ url, key }, "send-email:ip", clientIp(req), 300, 60)
  if (ipCheck === "limited") {
    return Response.json(
      { ok: false, error: "Too many requests." },
      { status: 429, headers: { "Retry-After": "60" } },
    )
  }
  if (ipCheck === "error") return new Response("Rate limiter unavailable", { status: 503 })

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

  let payload: unknown
  try {
    payload = JSON.parse(rawBody)
  } catch {
    return new Response("Bad JSON", { status: 400 })
  }
  if (!isRecord(payload) || !isRecord(payload.record)) {
    return new Response("Invalid notification payload", { status: 400 })
  }
  const record = payload.record
  if (!validNotificationRecord(record)) {
    return new Response("Invalid notification payload", { status: 400 })
  }
  const notificationId = typeof record.id === "string" ? record.id : ""
  if (!notificationId) return Response.json({ ok: true, skipped: "no notification id" })

  const notificationCheck = await rateLimit(
    { url, key },
    "send-email:notification",
    notificationId,
    5,
    60,
  )
  if (notificationCheck === "limited") {
    return Response.json(
      { ok: false, error: "Too many requests." },
      { status: 429, headers: { "Retry-After": "60" } },
    )
  }
  if (notificationCheck === "error") return new Response("Rate limiter unavailable", { status: 503 })

  const apiUrl = (Deno.env.get("EMAIL_API_URL") ?? "https://api.resend.com/emails").trim()
  const apiKey = (Deno.env.get("EMAIL_API_KEY") ?? "").trim()
  const from = (Deno.env.get("EMAIL_FROM") ?? "").trim()
  if (!apiUrl || !apiKey || !from) {
    return Response.json({ ok: true, skipped: "email not configured" })
  }
  if (!apiUrl.startsWith("https://")) {
    return new Response("Email API URL must use HTTPS", { status: 500 })
  }
  if (from.length > 200 || CONTROL_RE.test(from)) {
    return new Response("EMAIL_FROM is invalid", { status: 500 })
  }

  const lookupHeaders = { apikey: key, authorization: `Bearer ${key}` }
  let stored: NotificationRecord | undefined
  try {
    const rowResponse = await fetchWithTimeout(
      `${url}/rest/v1/notifications?id=eq.${encodeURIComponent(notificationId)}&select=id,user_id,title,body`,
      { headers: lookupHeaders },
      8000,
    )
    if (!rowResponse.ok) {
      return new Response("Notification lookup failed", { status: 502 })
    }
    const rows = (await rowResponse.json()) as NotificationRecord[]
    stored = rows[0]
  } catch {
    return new Response("Notification lookup failed", { status: 502 })
  }
  if (!stored?.user_id) return Response.json({ ok: true, skipped: "notification not found" })

  let email = ""
  try {
    const userResponse = await fetchWithTimeout(
      `${url}/rest/v1/users?id=eq.${encodeURIComponent(stored.user_id)}&select=email`,
      { headers: lookupHeaders },
      8000,
    )
    if (!userResponse.ok) {
      return new Response("Email lookup failed", { status: 502 })
    }
    const rows = (await userResponse.json()) as { email?: string }[]
    email = (rows[0]?.email ?? "").trim().toLowerCase()
  } catch {
    return new Response("Email lookup failed", { status: 502 })
  }
  if (!email) return Response.json({ ok: true, skipped: "no email address" })
  if (email.length > 254 || !EMAIL_RE.test(email)) {
    return Response.json({ ok: true, skipped: "invalid email address" })
  }

  const title = (stored.title ?? "").trim().slice(0, 200) || "Shubham Power Connect"
  const body = (stored.body ?? "").trim().slice(0, 1000) || "You have a new notification."

  try {
    const response = await fetchWithTimeout(
      apiUrl,
      {
        method: "POST",
        headers: {
          Authorization: `Bearer ${apiKey}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          from,
          to: [email],
          subject: title,
          text: body,
        }),
      },
      8000,
    )
    if (!response.ok) {
      return Response.json({ ok: false, sent: false, error: "Email service failed." }, { status: 502 })
    }
    return Response.json({ ok: true, sent: true })
  } catch {
    return Response.json(
      { ok: false, sent: false, error: "Email service could not be reached." },
      { status: 502 },
    )
  }
})
