// Sends a push notification to every device of the notification's user.
//
// A Supabase Database Webhook calls this function on INSERT into
// public.notifications. Android tokens go to Firebase Cloud Messaging (FCM
// HTTP v1). iOS tokens go to Apple Push Notification service (APNs, token
// auth). The device tokens live in public.device_tokens.
//
// Required Edge Function secrets (see .env.example):
//   FIREBASE_SERVICE_ACCOUNT, APNS_KEY, APNS_KEY_ID, APNS_TEAM_ID,
//   APNS_BUNDLE_ID, and optionally APNS_PRODUCTION=true.

interface ServiceAccount {
  project_id: string
  client_email: string
  private_key: string
  token_uri?: string
}

interface NotificationRecord {
  id?: string
  user_id: string
  title?: string
  body?: string
  kind?: string
  order_id?: string
  conversation_id?: string
}

interface DeviceToken {
  platform: "ANDROID" | "IOS"
  token: string
}

const MAX_BODY_BYTES = 64 * 1024
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
const CONTROL_RE = /[\u0000-\u001f\u007f]/

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value)
}

function validTextField(
  value: unknown,
  maxLength: number,
  allowNewlines = false,
): value is string {
  if (typeof value !== "string" || value.length > maxLength) return false
  const control = allowNewlines
    ? value.replace(/[\n\r\t]/g, "")
    : value
  return !CONTROL_RE.test(control)
}

function validNotificationRecord(record: Record<string, unknown>): boolean {
  if (record.id !== undefined && (typeof record.id !== "string" || !UUID_RE.test(record.id))) {
    return false
  }
  const fields: [string, number, boolean][] = [
    ["user_id", 128, false],
    ["kind", 30, false],
    ["order_id", 128, false],
    ["conversation_id", 128, false],
    ["title", 200, false],
    ["body", 1000, true],
  ]
  for (const [field, max, newlines] of fields) {
    if (record[field] !== undefined && !validTextField(record[field], max, newlines)) {
      return false
    }
  }
  return true
}

interface SendResult {
  platform: string
  token: string
  ok: boolean
  unregistered: boolean
  error?: string
}

function b64url(data: Uint8Array | string): string {
  const bytes = typeof data === "string" ? new TextEncoder().encode(data) : data
  let text = ""
  for (const byte of bytes) text += String.fromCharCode(byte)
  return btoa(text).replaceAll("+", "-").replaceAll("/", "_").replace(/=+$/, "")
}

function pemToDer(pem: string): Uint8Array {
  const clean = pem
    .replace(/-----BEGIN [^-]+-----/, "")
    .replace(/-----END [^-]+-----/, "")
    .replace(/\s+/g, "")
  const binary = atob(clean)
  const der = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i++) der[i] = binary.charCodeAt(i)
  return der
}

async function signJwt(
  header: Record<string, unknown>,
  payload: Record<string, unknown>,
  key: CryptoKey,
  algorithm: AlgorithmIdentifier | EcdsaParams,
): Promise<string> {
  const unsigned = `${b64url(JSON.stringify(header))}.${b64url(JSON.stringify(payload))}`
  const signature = await crypto.subtle.sign(
    algorithm,
    key,
    new TextEncoder().encode(unsigned),
  )
  return `${unsigned}.${b64url(new Uint8Array(signature))}`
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

// Uses the shared database limiter (public.rate_limit_hit) with the service key.
// The Edge Function runtime is stateless, so an in-memory counter would not
// hold across requests.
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

function tooManyRequests(): Response {
  return Response.json(
    { ok: false, error: "Too many requests. Please wait a moment and try again." },
    { status: 429, headers: { "Retry-After": "60" } },
  )
}

let googleCache: { token: string; expiresAt: number } | null = null

async function googleAccessToken(serviceAccount: ServiceAccount): Promise<string> {
  if (googleCache && Date.now() < googleCache.expiresAt - 60_000) {
    return googleCache.token
  }
  const now = Math.floor(Date.now() / 1000)
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToDer(serviceAccount.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  )
  const assertion = await signJwt(
    { alg: "RS256", typ: "JWT" },
    {
      iss: serviceAccount.client_email,
      scope: "https://www.googleapis.com/auth/firebase.messaging",
      aud: serviceAccount.token_uri ?? "https://oauth2.googleapis.com/token",
      iat: now,
      exp: now + 3600,
    },
    key,
    "RSASSA-PKCS1-v1_5",
  )
  const response = await fetch(serviceAccount.token_uri ?? "https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  })
  if (!response.ok) {
    throw new Error(`Google token request failed: ${response.status} ${await response.text()}`)
  }
  const data = await response.json()
  googleCache = {
    token: data.access_token,
    expiresAt: Date.now() + (data.expires_in ?? 3600) * 1000,
  }
  return googleCache.token
}

let apnsCache: { token: string; madeAt: number } | null = null

async function apnsToken(): Promise<string> {
  if (apnsCache && Date.now() - apnsCache.madeAt < 50 * 60_000) {
    return apnsCache.token
  }
  const keyPem = Deno.env.get("APNS_KEY") ?? ""
  const keyId = Deno.env.get("APNS_KEY_ID") ?? ""
  const teamId = Deno.env.get("APNS_TEAM_ID") ?? ""
  if (!keyPem || !keyId || !teamId) {
    throw new Error("APNS_KEY, APNS_KEY_ID or APNS_TEAM_ID is not set")
  }
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToDer(keyPem),
    { name: "ECDSA", namedCurve: "P-256" },
    false,
    ["sign"],
  )
  const token = await signJwt(
    { alg: "ES256", kid: keyId },
    { iss: teamId, iat: Math.floor(Date.now() / 1000) },
    key,
    { name: "ECDSA", hash: "SHA-256" },
  )
  apnsCache = { token, madeAt: Date.now() }
  return token
}

async function sendAndroid(
  token: string,
  title: string,
  body: string,
  data: Record<string, string>,
): Promise<SendResult> {
  const raw = Deno.env.get("FIREBASE_SERVICE_ACCOUNT") ?? ""
  if (!raw) throw new Error("FIREBASE_SERVICE_ACCOUNT is not set")
  const serviceAccount: ServiceAccount = JSON.parse(raw)
  const accessToken = await googleAccessToken(serviceAccount)
  const response = await fetch(
    `https://fcm.googleapis.com/v1/projects/${serviceAccount.project_id}/messages:send`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        message: {
          token,
          notification: { title, body },
          data,
          android: {
            priority: "HIGH",
            notification: { channel_id: "notifications", sound: "default" },
          },
        },
      }),
    },
  )
  if (response.ok) return { platform: "ANDROID", token, ok: true, unregistered: false }
  return {
    platform: "ANDROID",
    token,
    ok: false,
    unregistered: response.status === 404,
    error: `FCM ${response.status}: ${await response.text()}`,
  }
}

async function sendIos(
  token: string,
  title: string,
  body: string,
  data: Record<string, string>,
): Promise<SendResult> {
  const bundleId = Deno.env.get("APNS_BUNDLE_ID") ?? ""
  if (!bundleId) throw new Error("APNS_BUNDLE_ID is not set")
  const production = (Deno.env.get("APNS_PRODUCTION") ?? "false") === "true"
  const host = production ? "https://api.push.apple.com" : "https://api.sandbox.push.apple.com"
  const response = await fetch(`${host}/3/device/${token}`, {
    method: "POST",
    headers: {
      authorization: `bearer ${await apnsToken()}`,
      "apns-topic": bundleId,
      "apns-push-type": "alert",
      "apns-priority": "10",
      "content-type": "application/json",
    },
    body: JSON.stringify({
      aps: { alert: { title, body }, sound: "default" },
      kind: data.kind,
      order_id: data.order_id,
      conversation_id: data.conversation_id,
    }),
  })
  if (response.ok) return { platform: "IOS", token, ok: true, unregistered: false }
  return {
    platform: "IOS",
    token,
    ok: false,
    unregistered: response.status === 410,
    error: `APNs ${response.status}: ${await response.text()}`,
  }
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return new Response("Method not allowed", { status: 405 })
  const { url, key, keys } = supabaseConfig()
  if (!url || !key) return new Response("Supabase keys are missing", { status: 500 })
  if (!url.startsWith("https://")) {
    return new Response("Supabase URL must use HTTPS", { status: 500 })
  }
  // Only a server-side secret key may call this function. The publishable key
  // is public and must never authorize a push send.
  const auth = req.headers.get("authorization") ?? ""
  if (!keys.some((candidate) => auth === `Bearer ${candidate}`)) {
    return new Response("Unauthorized", { status: 401 })
  }

  // Limit each IP and each notification id separately.
  const ipCheck = await rateLimit({ url, key }, "send-push:ip", clientIp(req), 300, 60)
  if (ipCheck === "limited") return tooManyRequests()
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
  if (!record.id) return Response.json({ ok: true, skipped: "no notification id" })
  const notificationId = String(record.id)

  const notificationCheck = await rateLimit(
    { url, key },
    "send-push:notification",
    notificationId,
    5,
    60,
  )
  if (notificationCheck === "limited") return tooManyRequests()
  if (notificationCheck === "error") return new Response("Rate limiter unavailable", { status: 503 })

  // Read the stored row, so the push carries the real text and only an
  // existing notification can be pushed.
  const rowResponse = await fetch(
    `${url}/rest/v1/notifications?id=eq.${encodeURIComponent(notificationId)}&select=id,user_id,title,body,kind,order_id,conversation_id`,
    { headers: { apikey: key, authorization: `Bearer ${key}` } },
  )
  if (!rowResponse.ok) {
    return new Response(`Notification lookup failed: ${rowResponse.status}`, { status: 502 })
  }
  const rows = (await rowResponse.json()) as NotificationRecord[]
  const stored = rows[0]
  if (!stored?.user_id) return Response.json({ ok: true, skipped: "notification not found" })

  const tokensResponse = await fetch(
    `${url}/rest/v1/device_tokens?select=platform,token&user_id=eq.${encodeURIComponent(stored.user_id)}`,
    { headers: { apikey: key, authorization: `Bearer ${key}` } },
  )
  if (!tokensResponse.ok) {
    return new Response(`Token lookup failed: ${tokensResponse.status}`, { status: 502 })
  }
  const devices = (await tokensResponse.json()) as DeviceToken[]

  const title = stored.title?.trim() || "Shubham Power Connect"
  const body = stored.body?.trim() || "You have a new notification."
  const data = {
    kind: stored.kind ?? "",
    order_id: stored.order_id ?? "",
    conversation_id: stored.conversation_id ?? "",
  }

  const settled = await Promise.allSettled(
    devices.map((device) =>
      device.platform === "IOS"
        ? sendIos(device.token, title, body, data)
        : sendAndroid(device.token, title, body, data),
    ),
  )
  const outcomes: SendResult[] = settled.map((result, index) =>
    result.status === "fulfilled"
      ? result.value
      : {
        platform: devices[index].platform,
        token: devices[index].token,
        ok: false,
        unregistered: false,
        error: String(result.reason),
      },
  )

  // Remove tokens that FCM or APNs says are no longer valid.
  await Promise.all(
    outcomes
      .filter((outcome) => outcome.unregistered)
      .map((outcome) =>
        fetch(
          `${url}/rest/v1/device_tokens?platform=eq.${outcome.platform}&token=eq.${encodeURIComponent(outcome.token)}`,
          { method: "DELETE", headers: { apikey: key, authorization: `Bearer ${key}` } },
        )
      ),
  )

  const failed = outcomes.filter((outcome) => !outcome.ok)
  return Response.json({
    ok: failed.length === 0,
    sent: outcomes.length - failed.length,
    failed: failed.length,
    errors: failed.map((outcome) => outcome.error),
  })
})
