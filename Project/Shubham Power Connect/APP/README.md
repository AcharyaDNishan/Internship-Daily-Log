# Shubham Power Connect

Kotlin Multiplatform app for Android, iOS, Web (JS and Wasm) and Desktop (JVM).
The backend is Supabase (PostgreSQL functions, storage and an Edge Function for push).

## Project layout

- `shared/` — shared UI and data code for all targets.
- `androidApp/` — Android entry point.
- `iosApp/` — iOS entry point (open in Xcode).
- `desktopApp/` — Desktop JVM entry point.
- `webApp/` — Web entry point (JS and Wasm targets).
- `supabase/schema.sql` — the only database schema to apply.
- `supabase/functions/send-push/` — Edge Function that sends FCM/APNs push.
- `supabase/tests/` — SQL tests and the local smoke test runner.

`setup_tables.sql` was removed. Use `supabase/schema.sql` for a fresh database and for updates.

## Requirements

- JDK 17 or newer.
- Android SDK. Put `sdk.dir=/path/to/Android/Sdk` in `local.properties` (ignored by git).
- Node.js and Yarn (Gradle sets these up for the Web targets).
- PostgreSQL 14 or newer for the SQL tests.
- A Supabase project for the app itself.

## Environment and configuration

### App configuration

- Put `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` in the ignored
  `local.properties` file, or set them as environment variables. Gradle
  generates the app config at build time. Do not hardcode these values in
  source. Use the **publishable key only** (`sb_publishable_...`). Never put
  a secret or `service_role` key in the app.
- `local.properties` is ignored by git. Android also needs `sdk.dir` in this
  file.
- `androidApp/google-services.json` — local Firebase config for Android push.
- `iosApp/GoogleService-Info.plist` — local Firebase config for iOS push.
- Both Firebase files are ignored by git. Get them from the Firebase console
  and keep them local.
- Restrict the Firebase API keys in Google Cloud Console. Limit the Android
  key to package `com.nishan.shubhampowerconnect` and the release signing SHA-1.
  Limit the iOS key to bundle `com.nishan.shubhampowerconnect`. Limit both keys
  to the Firebase APIs the app uses. Client API keys are not secrets; the
  restriction is what protects them.
- Push is optional. The app works without Firebase config; push is skipped.
- If a key was ever committed, rotate it in the provider console and check the
  old key is restricted or deleted.

### Database setup

1. Open the Supabase SQL editor and run `supabase/schema.sql`.
   The script is safe to run more than once. It creates tables, RPC functions,
   RLS policies, storage buckets and the Realtime hooks.
2. New signups always get the `CUSTOMER` role. To make the first admin, run:

   ```sql
   update public.users set role = 'ADMIN' where phone_number = '98XXXXXXXX';
   ```

3. All admin actions are checked in SQL (`public.assert_admin`). Keep the
   tables closed to clients; the app calls RPC functions only.
4. Public RPCs and the `send-push` Edge Function have fixed-window rate limits
   in `public.request_rate_limits`, using the client IP from PostgREST request
   headers. Clients cannot call the limiter helpers or read the table directly.
   Limits cover signup, login, password reset, profile save, delivery quotes,
   orders, chat, notifications and device tokens. Login has an extra account
   lock: after 5 wrong passwords the account is blocked for 15 minutes from
   every IP address, and a successful sign-in clears the failed count. Failed
   sign-ins and wrong reset codes return a normal result row so their attempt
   counts are saved (a raised SQL error would roll the count back). The Edge Function calls
   `public.rate_limit_hit` with the service key; it allows 300 calls per IP per
   minute and 5 calls per notification id per minute.
5. Public RPCs and `send-push` validate their inputs: required fields, length
   limits, phone and password formats, money and stock ranges, URL schemes,
   allowed status values and JSON item shapes. Reject bad input before any
   write, lookup or push.
6. API requests use HTTPS only. The app sends its session access token in the
   `x-app-access-token` header. Protected RPCs check that token against the
   hashed, unrevoked, unexpired session in `public.user_sessions` and require
   the supplied user/admin id to match the token owner. Missing, expired,
   revoked or mismatched tokens are rejected. The database stores only token
   hashes; the app keeps the access token in memory and stores the session in
   Android Keystore-encrypted storage, an iOS protected file excluded from
   backup, a user-only desktop file, or browser sessionStorage.
7. Sessions expire: access tokens last 1 hour and refresh tokens 30 days. The
   app refreshes the access token while it is open, and returns to the start
   screen when the session is missing, expired or revoked. Logout revokes the
   session in `public.user_sessions` at once, so its access and refresh tokens
   stop working. A password reset also revokes every live session of that
   account. Old session rows are never accepted after expiry or revocation.

### Firebase security rules

This app does not use Firebase Firestore. `firestore.rules` denies every read
and write, so an unused database cannot be left open. `firebase.json` points
Firebase CLI at that file.

Deploy the rules once to the Firebase project, or paste them into Firebase
Console -> Firestore -> Rules:

```bash
firebase deploy --only firestore:rules
```

All Supabase tables have row-level security enabled and client roles have no
table access except public stock reads. The SQL tests fail if any public table
loses RLS.

### Database indexes and backups

The schema indexes the columns used by the app's lookups and sorts, including
phone identity, company name, open admin orders, chat recency and the session
access token hash used by every signed-in request. Re-run `supabase/schema.sql`
to create any missing index.

Firestore is not used, so do not schedule Firestore exports; they would only
copy an empty database. Back up the Supabase PostgreSQL database instead:

1. On a Supabase paid plan, turn on daily automatic backups (and point-in-time
   recovery if needed) in Supabase Dashboard -> Database -> Backups. This is
   the primary backup and needs no setup in this repo.
2. For an off-site daily copy that works on any plan, add two GitHub repository
   secrets for `.github/workflows/database-backup.yml`:
   - `SUPABASE_DB_URL` — the direct Postgres connection string (port 5432, not
     the pooler) with the database password URL-encoded.
   - `BACKUP_PASSPHRASE` — a long random passphrase.

   The workflow runs daily at 02:00 UTC (and on manual dispatch), encrypts a
   `pg_dump` with GPG and keeps the artifact for 30 days. Keep the passphrase
   in a password manager; without it the backup cannot be restored:

   ```bash
   gpg --decrypt --passphrase '<passphrase>' backup.dump.gpg > backup.dump
   pg_restore --no-owner --no-privileges --clean --if-exists \
     --dbname "$SUPABASE_DB_URL" backup.dump
   ```

A database dump does not include uploaded Storage file bytes (product,
profile, banner and invoice images). Back those up separately from the
Supabase Storage dashboard or a Storage sync job.

### Edge Function configuration (`send-push`)

1. Copy `supabase/functions/.env.example` to `supabase/functions/.env`
   (ignored by git) for local work. Never commit this file.
2. Set the same names as Supabase secrets for production:
   `FIREBASE_SERVICE_ACCOUNT`, `APNS_KEY`, `APNS_KEY_ID`, `APNS_TEAM_ID`,
   `APNS_BUNDLE_ID`, and optional `APNS_PRODUCTION`.
3. `send-push` accepts only server-side secret keys
   (`SUPABASE_SERVICE_ROLE_KEY` or `SUPABASE_SECRET_KEYS`). It rejects the
   public publishable key.
4. The database trigger reads the service secret from Supabase Vault. Add it
   once with this SQL (replace the placeholder with a real server-side secret
   key from the Supabase dashboard):

   ```sql
   select vault.create_secret('<server_secret_key>', 'send_push_service_key');
   ```

   If this secret is missing, new notification rows still save, but push is
   skipped.
5. `supabase/config.toml` sets `verify_jwt = false` for this function because
   it checks the server secret itself.

## Build and run

- Android build: `./gradlew :androidApp:assembleDebug`
- Android run: use the IDE run configuration or `:androidApp:installDebug`
- Desktop run:
  - Hot reload: `./gradlew :desktopApp:hotRun --auto`
  - Standard run: `./gradlew :desktopApp:run`
- Web app:
  - Wasm target: `./gradlew :webApp:wasmJsBrowserDevelopmentRun`
  - JS target: `./gradlew :webApp:jsBrowserDevelopmentRun`
- iOS app: open `iosApp/` in Xcode and run it.

## Tests

### Kotlin unit tests

- Desktop/JVM: `./gradlew :shared:jvmTest`
- Android host test: `./gradlew :shared:testAndroidHostTest`
- Web: `./gradlew :shared:wasmJsTest` or `./gradlew :shared:jsTest`

These cover repositories, deal pricing, delivery state, order status rules
and cache/session storage.

### SQL tests (RLS, quotes, deal pricing, rate limiting, input validation, auth, smoke test)

Run everything against a temporary local PostgreSQL database:

```bash
./supabase/tests/run_local_tests.sh
```

The script creates a temporary database, applies `supabase/schema.sql`, runs
the tests and drops the database. It never touches the hosted Supabase project.

It runs:

- `supabase/tests/rls_admin_test.sql` — proves a `CUSTOMER` id cannot call any
  admin RPC, proves client roles cannot read or write closed tables, and checks
  that an `ADMIN` can still perform admin actions.
- `supabase/tests/delivery_quote_test.sql` — checks Haversine distance, valley
  detection, rate/minimum fee and out-of-valley zero fee.
- `supabase/tests/deal_pricing_test.sql` — checks percent and flat deals, best
  deal selection, expiry, category scope, zero clamp and order pricing.
- `supabase/tests/rate_limit_test.sql` — checks that clients cannot call the
  limiter directly, that the fixed window blocks after the limit and resets on
  expiry, that repeated failed logins lock the account even from new IPs, and
  that a successful sign-in clears the failure count.
- `supabase/tests/validation_test.sql` — checks that public RPCs reject bad
  phones, short or over-long passwords, long text, invalid URLs and ids,
  out-of-range prices, stock, dates and coordinates, malformed order items,
  unknown statuses and bad device tokens. It also checks that clients cannot
  call the internal validation helpers.
- `supabase/tests/auth_test.sql` — simulates PostgREST headers and checks that
  protected RPCs reject missing, expired, revoked, over-long and mismatched
  session tokens, that a customer token cannot act as another user or admin,
  and that a matching customer/admin token works. It also checks that logout
  and password reset revoke access and refresh tokens, and that expired
  refresh tokens cannot start a new access token.
- `supabase/tests/smoke_e2e.sql` — end-to-end database smoke test:
  signup → browse catalog/deal/banner → cart price + delivery quote → order →
  status advance → customer completion → chat. It rolls back all rows.

The SQL tests need a running PostgreSQL server and a user that can create a
database. They use the role names `anon` and `authenticated`; `setup.sql`
creates them when missing and adds small local stubs for Supabase `storage`
and `realtime`.
