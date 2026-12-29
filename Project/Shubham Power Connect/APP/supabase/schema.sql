-- Shubham Power Connect - Supabase schema
--
-- Run this once in the Supabase SQL editor (or `supabase db execute -f supabase/schema.sql`).
-- It expects a fresh database: the app's `users` table here replaces the old
-- Firebase-shaped table from schema.sql.
--
-- Every timestamp column is a bigint holding UTC epoch milliseconds. The app
-- formats these values in the device's local time zone for display.

create schema if not exists extensions;
create extension if not exists pgcrypto with schema extensions;

-- 0. Rate limiting -------------------------------------------------------
--
-- Public RPCs and the send-push Edge Function are reachable with the
-- publishable key, so the sensitive ones count calls per caller and scope in
-- a fixed window. Over the limit they stop before any lookup, write or
-- password check runs.
--
-- PostgREST puts the request headers in the `request.headers` setting, which
-- gives the client IP behind Supabase. Outside PostgREST (local SQL tests) the
-- IP falls back to 'local'.

create table if not exists public.request_rate_limits (
    scope text not null,
    identity text not null,
    window_start bigint not null,
    hit_count integer not null,
    expires_at bigint not null,
    primary key (scope, identity)
);

create index if not exists request_rate_limits_expires_idx
    on public.request_rate_limits (expires_at);

alter table public.request_rate_limits enable row level security;
revoke all on table public.request_rate_limits from anon, authenticated;

create or replace function public.request_client_ip()
returns text
language plpgsql
stable
as $$
declare
    v_headers jsonb;
    v_ip text;
begin
    begin
        v_headers := coalesce(nullif(current_setting('request.headers', true), ''), '{}')::jsonb;
    exception when others then
        v_headers := '{}'::jsonb;
    end;
    v_ip := coalesce(
        nullif(trim(v_headers ->> 'cf-connecting-ip'), ''),
        nullif(trim(split_part(coalesce(v_headers ->> 'x-forwarded-for', ''), ',', 1)), ''),
        nullif(trim(v_headers ->> 'x-real-ip'), ''),
        'local'
    );
    return left(v_ip, 128);
end;
$$;

revoke all on function public.request_client_ip() from public, anon, authenticated;

-- Counts one hit and returns true while the caller is under the limit.
-- Returns false when the fixed window is used up. Internal helper: clients
-- cannot call it directly.
create or replace function public.rate_limit_hit(
    p_scope text,
    p_identity text,
    p_limit integer,
    p_window_seconds integer
)
returns boolean
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_limit integer := greatest(coalesce(p_limit, 1), 1);
    v_window integer := greatest(coalesce(p_window_seconds, 60), 1);
    v_count integer;
begin
    insert into public.request_rate_limits as rl (
        scope, identity, window_start, hit_count, expires_at
    ) values (
        left(coalesce(p_scope, ''), 80),
        left(coalesce(p_identity, ''), 200),
        v_now,
        1,
        v_now + v_window * 1000::bigint
    )
    on conflict (scope, identity) do update
    set window_start = case when rl.expires_at <= v_now then v_now else rl.window_start end,
        hit_count = case when rl.expires_at <= v_now then 1 else rl.hit_count + 1 end,
        expires_at = case when rl.expires_at <= v_now
                          then v_now + v_window * 1000::bigint
                          else rl.expires_at end
    returning rl.hit_count into v_count;

    -- Drop old buckets so the table does not grow without a bound.
    delete from public.request_rate_limits
    where expires_at < v_now - 60 * 60 * 1000::bigint;

    return v_count <= v_limit;
end;
$$;

-- Same check for the RPCs: raises when the caller is over the limit.
create or replace function public.enforce_rate_limit(
    p_scope text,
    p_identity text,
    p_limit integer,
    p_window_seconds integer
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    if not public.rate_limit_hit(p_scope, p_identity, p_limit, p_window_seconds) then
        raise exception 'Too many requests. Please wait a moment and try again.';
    end if;
end;
$$;

revoke all on function public.rate_limit_hit(text, text, integer, integer) from public, anon, authenticated;
revoke all on function public.enforce_rate_limit(text, text, integer, integer) from public, anon, authenticated;

-- The send-push Edge Function calls rate_limit_hit with the service key.
do $$
begin
    if exists (select 1 from pg_roles where rolname = 'service_role') then
        grant execute on function public.rate_limit_hit(text, text, integer, integer) to service_role;
    end if;
end
$$;

-- 0a. Login attempt protection -------------------------------------------
--
-- Besides the fixed-window call limits, failed passwords are counted per
-- account and per client. After 5 failures an account is locked for 15
-- minutes, from every IP address. A successful sign-in clears the account
-- failure count. These helpers are internal; clients cannot call them.

create or replace function public.login_is_locked(p_phone text, p_ip text)
returns boolean
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select exists (
        select 1
        from public.request_rate_limits rl
        where rl.expires_at > (extract(epoch from now()) * 1000)::bigint
          and (
              (rl.scope = 'login:fail:account'
                  and rl.identity = left(coalesce(p_phone, ''), 64)
                  and rl.hit_count >= 5)
              or
              (rl.scope = 'login:fail:ip'
                  and rl.identity = left(coalesce(p_ip, ''), 128)
                  and rl.hit_count >= 20)
          )
    );
$$;

create or replace function public.login_record_failure(p_phone text, p_ip text)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.rate_limit_hit(
        'login:fail:account', left(coalesce(p_phone, ''), 64), 5, 900
    );
    perform public.rate_limit_hit(
        'login:fail:ip', left(coalesce(p_ip, ''), 128), 20, 900
    );
end;
$$;

create or replace function public.login_clear_failures(p_phone text)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    delete from public.request_rate_limits
    where scope = 'login:fail:account'
      and identity = left(coalesce(p_phone, ''), 64);
end;
$$;

revoke all on function public.login_is_locked(text, text) from public, anon, authenticated;
revoke all on function public.login_record_failure(text, text) from public, anon, authenticated;
revoke all on function public.login_clear_failures(text) from public, anon, authenticated;

-- 0b. Input validation --------------------------------------------------
--
-- Internal guards for arguments that come from the app or the network. They
-- trim text, reject control characters and enforce length, format and range.
-- Clients cannot call them directly.

create or replace function public.valid_text(
    p_value text,
    p_max_length integer,
    p_label text,
    p_allow_newlines boolean default false
)
returns text
language plpgsql
immutable
as $$
declare
    v_value text := trim(coalesce(p_value, ''));
begin
    if char_length(v_value) > greatest(coalesce(p_max_length, 1), 1) then
        raise exception '% is too long (maximum % characters).', p_label, p_max_length;
    end if;

    if p_allow_newlines then
        if regexp_replace(
            v_value, '[' || chr(9) || chr(10) || chr(13) || ']', '', 'g'
        ) ~ '[[:cntrl:]]' then
            raise exception '% contains invalid characters.', p_label;
        end if;
    elsif v_value ~ '[[:cntrl:]]' then
        raise exception '% contains invalid characters.', p_label;
    end if;

    return v_value;
end;
$$;

create or replace function public.valid_id(
    p_value text,
    p_label text default 'ID'
)
returns text
language plpgsql
immutable
as $$
declare
    v_value text := trim(coalesce(p_value, ''));
begin
    if v_value = '' then
        raise exception 'Missing %.', p_label;
    end if;
    if char_length(v_value) > 128
       or v_value !~ '^[A-Za-z0-9_][A-Za-z0-9_.:@+-]*$' then
        raise exception 'Invalid %.', p_label;
    end if;
    return v_value;
end;
$$;

create or replace function public.valid_optional_id(
    p_value text,
    p_label text default 'ID'
)
returns text
language plpgsql
immutable
as $$
declare
    v_value text := trim(coalesce(p_value, ''));
begin
    if v_value = '' then
        return null;
    end if;
    return public.valid_id(v_value, p_label);
end;
$$;

-- Returns the one canonical E.164 form of a phone number, or null when the
-- input is not a usable number. Every account lookup and write uses this form,
-- so 98XXXXXXXX, 098XXXXXXXX, 97798XXXXXXXX and +97798XXXXXXXX are the same
-- phone identity and cannot create separate accounts.
create or replace function public.normalize_phone(p_phone text)
returns text
language plpgsql
immutable
as $$
declare
    v_phone text := trim(coalesce(p_phone, ''));
    v_digits text := regexp_replace(coalesce(p_phone, ''), '[^0-9]', '', 'g');
begin
    if v_phone = ''
       or char_length(v_phone) > 20
       or v_phone !~ '^\+?[0-9]+$' then
        return null;
    end if;

    if left(v_phone, 1) = '+' then
        return case
            when char_length(v_digits) between 8 and 15 then '+' || v_digits
            else null
        end;
    elsif left(v_digits, 3) = '977' and char_length(v_digits) = 13 then
        return '+' || v_digits;
    elsif char_length(v_digits) = 10 and left(v_digits, 1) = '9' then
        return '+977' || v_digits;
    elsif char_length(v_digits) = 11 and left(v_digits, 2) = '09' then
        return '+977' || substring(v_digits from 2);
    elsif char_length(v_digits) between 11 and 15 then
        return '+' || v_digits;
    end if;

    return null;
end;
$$;

create or replace function public.valid_phone(p_phone text)
returns text
language plpgsql
immutable
as $$
declare
    v_phone text := public.normalize_phone(p_phone);
begin
    if v_phone is null then
        raise exception 'Enter a valid phone number, e.g. 98XXXXXXXX';
    end if;

    return v_phone;
end;
$$;

create or replace function public.valid_password(
    p_password text,
    p_min_length integer default 1
)
returns text
language plpgsql
immutable
as $$
declare
    v_password text := coalesce(p_password, '');
begin
    if trim(v_password) = '' then
        raise exception 'Please set a password';
    end if;

    if char_length(v_password) < greatest(coalesce(p_min_length, 1), 1) then
        raise exception 'Password must be at least % characters long.', p_min_length;
    end if;

    -- bcrypt only uses the first 72 bytes, so longer passwords add no strength.
    if octet_length(v_password) > 72 then
        raise exception 'Password is too long (maximum 72 bytes).';
    end if;

    if v_password ~ '[[:cntrl:]]' then
        raise exception 'Password contains invalid characters.';
    end if;

    return v_password;
end;
$$;

create or replace function public.valid_url(
    p_url text,
    p_label text,
    p_required boolean default false
)
returns text
language plpgsql
immutable
as $$
declare
    v_url text := trim(coalesce(p_url, ''));
begin
    if v_url = '' then
        if p_required then
            raise exception 'Add a % first.', p_label;
        end if;
        return '';
    end if;

    if char_length(v_url) > 2048 then
        raise exception '% is too long (maximum 2048 characters).', p_label;
    end if;

    if v_url ~ '[[:cntrl:]]' or v_url ~ '[[:space:]]'
       or v_url !~* '^https://[^/?#[:space:]]+' then
        raise exception 'Enter a valid % URL.', p_label;
    end if;

    return v_url;
end;
$$;

create or replace function public.valid_amount(
    p_value numeric,
    p_label text,
    p_max numeric default 9999999999.99
)
returns numeric
language plpgsql
immutable
as $$
declare
    v_value numeric := coalesce(p_value, 0);
begin
    if v_value::text in ('NaN', 'Infinity', '-Infinity')
       or v_value < 0 or v_value > p_max then
        raise exception '% must be between 0 and %.', p_label, p_max;
    end if;
    return v_value;
end;
$$;

revoke all on function public.valid_text(text, integer, text, boolean) from public, anon, authenticated;
revoke all on function public.valid_id(text, text) from public, anon, authenticated;
revoke all on function public.valid_optional_id(text, text) from public, anon, authenticated;
revoke all on function public.normalize_phone(text) from public, anon, authenticated;
revoke all on function public.valid_phone(text) from public, anon, authenticated;
revoke all on function public.valid_password(text, integer) from public, anon, authenticated;
revoke all on function public.valid_url(text, text, boolean) from public, anon, authenticated;
revoke all on function public.valid_amount(numeric, text, numeric) from public, anon, authenticated;

-- 0c. Authenticated API requests -----------------------------------------
--
-- The app has no Supabase Auth session, so it sends its session access token
-- in the `x-app-access-token` request header. PostgREST copies client headers
-- into the `request.headers` setting, and the guards below check that token
-- against the hashed, live, unrevoked row in public.user_sessions and that the
-- account is active. The caller id must match the session owner, so a client
-- can no longer act as another user or admin by changing the id argument.
--
-- Direct database sessions (owner, migrations and local SQL tests) have no
-- PostgREST headers and are already trusted.

create or replace function public.request_access_token()
returns text
language plpgsql
stable
as $$
declare
    v_headers text := nullif(current_setting('request.headers', true), '');
    v_token text;
begin
    if v_headers is null then
        return '';
    end if;
    begin
        v_token := trim(coalesce((v_headers::jsonb ->> 'x-app-access-token'), ''));
    exception when others then
        v_token := '';
    end;
    if char_length(v_token) > 128 or v_token ~ '[[:cntrl:]]' then
        return '';
    end if;
    return v_token;
end;
$$;

create or replace function public.require_session_user()
returns text
language plpgsql
stable
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_token text;
    v_user_id text;
begin
    if nullif(current_setting('request.headers', true), '') is null then
        -- A direct database session (owner, migration, local test) has no
        -- PostgREST header block and is trusted. A client role must never skip
        -- the token check because the header block is missing. Read the role
        -- setting, because current_user is this function owner.
        if coalesce(current_setting('role', true), 'none') in ('anon', 'authenticated') then
            raise exception 'Please sign in again.';
        end if;
        return null;
    end if;

    v_token := public.request_access_token();
    if v_token = '' then
        raise exception 'Please sign in again.';
    end if;

    select s.user_id into v_user_id
    from public.user_sessions s
    join public.users u on u.id = s.user_id
    where s.access_token_hash = encode(digest(v_token, 'sha256'), 'hex')
      and s.revoked_at is null
      and s.access_expires_at > v_now
      and u.account_status = 'ACTIVE'
    limit 1;

    if v_user_id is null then
        raise exception 'Your session has expired. Please log in again.';
    end if;

    return v_user_id;
end;
$$;

create or replace function public.assert_authenticated(p_user_id text)
returns void
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_user_id text := public.require_session_user();
begin
    if v_user_id is null then
        return;
    end if;
    if p_user_id is distinct from v_user_id then
        raise exception 'You cannot act for another account.';
    end if;
end;
$$;

revoke all on function public.request_access_token() from public, anon, authenticated;
revoke all on function public.require_session_user() from public, anon, authenticated;
revoke all on function public.assert_authenticated(text) from public, anon, authenticated;

-- 0d. Storage access ------------------------------------------------------
--
-- Every Storage bucket is private. Supabase Storage copies the HTTP request
-- headers into the database, so the helpers below read the same
-- `x-app-access-token` header as the RPC guards and answer whether the caller
-- may read or write one object. Storage policies use these helpers; clients
-- cannot change objects directly.

create or replace function public.storage_session_user()
returns text
language plpgsql
stable
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_headers text := nullif(current_setting('request.headers', true), '');
    v_token text;
    v_user_id text;
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    if v_headers is null then
        return null;
    end if;
    begin
        v_token := trim(coalesce((v_headers::jsonb ->> 'x-app-access-token'), ''));
    exception when others then
        v_token := '';
    end;
    if v_token = '' or char_length(v_token) > 128 or v_token ~ '[[:cntrl:]]' then
        return null;
    end if;

    select s.user_id into v_user_id
    from public.user_sessions s
    join public.users u on u.id = s.user_id
    where s.access_token_hash = encode(digest(v_token, 'sha256'), 'hex')
      and s.revoked_at is null
      and s.access_expires_at > v_now
      and u.account_status = 'ACTIVE'
    limit 1;

    return v_user_id;
end;
$$;

create or replace function public.storage_is_admin()
returns boolean
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_user text := public.storage_session_user();
begin
    if v_user is null then
        return false;
    end if;
    return exists (
        select 1 from public.users u
        where u.id = v_user
          and u.role = 'ADMIN'
          and u.account_status = 'ACTIVE'
    );
end;
$$;

create or replace function public.storage_can_read(p_bucket text, p_object text)
returns boolean
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_user text := public.storage_session_user();
    v_object text := coalesce(p_object, '');
begin
    if v_user is null then
        return false;
    end if;

    -- Shop-wide pictures are visible to every signed-in account.
    if p_bucket in ('product_images', 'banners') then
        return true;
    end if;

    -- A profile picture is readable by its owner and by admins.
    if p_bucket = 'profile_pictures' then
        return public.storage_is_admin()
            or split_part(v_object, '/', 1) = v_user
            or left(v_object, char_length('profile_pictures/' || v_user || '_'))
                = 'profile_pictures/' || v_user || '_';
    end if;

    -- Invoices, bilty pictures and the shop QR code.
    if p_bucket = 'invoices' then
        if public.storage_is_admin() then
            return true;
        end if;
        if v_object like 'shop/%' then
            return true;
        end if;
        if v_object like 'orders/%' then
            return exists (
                select 1 from public.orders o
                where o.user_id = v_user
                  and left(v_object, char_length('orders/' || o.id || '_'))
                      = 'orders/' || o.id || '_'
            );
        end if;
    end if;

    return false;
end;
$$;

create or replace function public.storage_can_write(p_bucket text, p_object text)
returns boolean
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_user text := public.storage_session_user();
begin
    if v_user is null then
        return false;
    end if;

    -- A user may only write inside their own profile folder.
    if p_bucket = 'profile_pictures' then
        return split_part(coalesce(p_object, ''), '/', 1) = v_user;
    end if;

    -- Catalog, banner, invoice and QR pictures are admin-managed.
    if p_bucket in ('product_images', 'banners', 'invoices') then
        return public.storage_is_admin();
    end if;

    return false;
end;
$$;

grant execute on function public.storage_session_user() to anon, authenticated;
grant execute on function public.storage_is_admin() to anon, authenticated;
grant execute on function public.storage_can_read(text, text) to anon, authenticated;
grant execute on function public.storage_can_write(text, text) to anon, authenticated;

-- 1. Users ---------------------------------------------------------------

create table if not exists public.users (
    id text primary key,
    phone_number text not null unique,
    role text not null default 'CUSTOMER',
    password_hash text not null default '',
    representative_name text not null default '',
    company_name text not null default '',
    vat_number text not null default '',
    location_address text not null default '',
    location_latitude double precision not null default 0,
    location_longitude double precision not null default 0,
    photo_url text not null default '',
    email text not null default '',
    account_status text not null default 'ACTIVE',
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists users_phone_number_idx on public.users (phone_number);
create unique index if not exists users_phone_identity_key
    on public.users (public.normalize_phone(phone_number));
create index if not exists users_vat_number_idx on public.users (vat_number);
-- Company lookups (members, admin company list, blacklist checks) match on
-- the trimmed, lowercased name. The index keeps those reads off a full scan.
create index if not exists users_company_name_idx
    on public.users (lower(trim(company_name)));

-- The table may already exist from an earlier run, so add the location columns here too.
alter table public.users add column if not exists location_latitude double precision not null default 0;
alter table public.users add column if not exists location_longitude double precision not null default 0;
alter table public.users add column if not exists email text not null default '';

-- No column in this table is nullable. Rows written by an earlier version of
-- this script may still hold NULLs, so fill them with the column default before
-- the NOT NULL constraints are applied.
update public.users set password_hash = '' where password_hash is null;
update public.users set representative_name = '' where representative_name is null;
update public.users set company_name = '' where company_name is null;
update public.users set vat_number = '' where vat_number is null;
update public.users set location_address = '' where location_address is null;
update public.users set photo_url = '' where photo_url is null;
update public.users set email = '' where email is null;

alter table public.users
    alter column password_hash set default '',
    alter column password_hash set not null,
    alter column representative_name set default '',
    alter column representative_name set not null,
    alter column company_name set default '',
    alter column company_name set not null,
    alter column vat_number set default '',
    alter column vat_number set not null,
    alter column location_address set default '',
    alter column location_address set not null,
    alter column photo_url set default '',
    alter column photo_url set not null;

-- No direct table access for clients: signup/login/profile go through the
-- SECURITY DEFINER functions below, so password hashes are never exposed.
alter table public.users enable row level security;
revoke all on table public.users from anon, authenticated;

-- Store every phone number in the same canonical form, so later lookups and the
-- unique identity index always see one value per real phone number.
create or replace function public.normalize_user_phone()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    new.phone_number := public.valid_phone(new.phone_number);
    return new;
end;
$$;

revoke all on function public.normalize_user_phone() from public, anon, authenticated;

drop trigger if exists users_normalize_phone on public.users;
create trigger users_normalize_phone
before insert or update of phone_number on public.users
for each row
execute function public.normalize_user_phone();

-- 2. Signup --------------------------------------------------------------

create or replace function public.register_user(
    p_id text,
    p_phone text,
    p_password text
)
returns table (id text, phone_number text)
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_phone text := trim(coalesce(p_phone, ''));
    v_id text;
    v_password text;
begin
    perform public.enforce_rate_limit(
        'register_user:ip', public.request_client_ip(), 10, 600
    );
    perform public.enforce_rate_limit(
        'register_user:phone',
        public.request_client_ip() || '|' || left(v_phone, 64),
        5,
        600
    );

    v_phone := public.valid_phone(p_phone);
    v_id := public.valid_id(
        coalesce(
            nullif(trim(p_id), ''),
            'user_' || right(regexp_replace(v_phone, '\D', '', 'g'), 10)
        ),
        'user ID'
    );
    v_password := public.valid_password(p_password, 8);

    if exists (
        select 1 from public.users u
        where u.id = v_id
           or public.normalize_phone(u.phone_number) = v_phone
    ) then
        -- Generic wording: do not reveal whether this phone already has an account.
        raise exception 'Could not create this account. Please check the details and try again.';
    end if;

    begin
        insert into public.users (id, phone_number, role, password_hash, created_at)
        values (
            v_id,
            v_phone,
            'CUSTOMER',
            crypt(v_password, gen_salt('bf')),
            (extract(epoch from now()) * 1000)::bigint
        );
    exception when unique_violation then
        -- Two signups for the same phone can pass the check above at the same
        -- time. The unique index catches that race, and the client gets a
        -- generic message instead of a raw database error.
        raise exception 'Could not create this account. Please check the details and try again.';
    end;

    return query select u.id, u.phone_number from public.users u where u.id = v_id;
end;
$$;

-- 3. Login ---------------------------------------------------------------
-- The role is returned so the app can show admin-only screens to ADMIN users.

drop function if exists public.verify_login(text, text);

create or replace function public.verify_login(
    p_phone text,
    p_password text
)
returns table (id text, phone_number text, role text)
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_ip text := public.request_client_ip();
    v_phone text;
    v_password text;
    v_user public.users%rowtype;
    v_hash text;
    v_computed text;
begin
    v_phone := public.valid_phone(p_phone);
    v_password := public.valid_password(p_password, 1);

    perform public.enforce_rate_limit('verify_login:ip', v_ip, 60, 300);
    perform public.enforce_rate_limit(
        'verify_login:phone',
        v_ip || '|' || left(v_phone, 64),
        10,
        300
    );
    perform public.enforce_rate_limit(
        'login:account', left(v_phone, 64), 20, 900
    );

    if public.login_is_locked(v_phone, v_ip) then
        raise exception 'Too many failed sign-in attempts. Please wait 15 minutes and try again.';
    end if;

    select * into v_user
    from public.users u
    where public.normalize_phone(u.phone_number) = v_phone
    limit 1;

    -- Run bcrypt even when the phone number is unknown, so response time
    -- does not reveal which accounts exist.
    v_hash := case
        when v_user.id is not null and v_user.password_hash <> ''
            then v_user.password_hash
        else '$2a$06$' || repeat('a', 53)
    end;
    v_computed := crypt(v_password, v_hash);

    if v_user.id is null
       or v_user.password_hash = ''
       or v_computed <> v_hash then
        perform public.login_record_failure(v_phone, v_ip);
        return;
    end if;

    perform public.login_clear_failures(v_phone);

    return query
    select v_user.id, v_user.phone_number, v_user.role;
end;
$$;

-- 4. Profile -------------------------------------------------------------
--
-- Called right after signup (ProfileSet.kt) and from profile edit.
-- Note: this trusts the supplied id because the app keeps its own session;
-- it only updates an existing row and never creates one.

drop function if exists public.save_profile(text, text, text, text, text, text);

create or replace function public.save_profile(
    p_id text,
    p_name text,
    p_company text,
    p_vat text,
    p_location text,
    p_photo_url text,
    p_latitude double precision default 0,
    p_longitude double precision default 0
)
returns void
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_vat text := trim(coalesce(p_vat, ''));
    v_company text;
    v_id text;
    v_name text;
    v_company_input text;
    v_location text;
    v_photo_url text;
begin
    v_id := public.valid_id(p_id, 'user ID');
    perform public.enforce_rate_limit(
        'save_profile',
        public.request_client_ip() || '|' || v_id,
        60,
        60
    );

    v_name := public.valid_text(p_name, 120, 'Name');
    if v_name ~ '[0-9]' then
        raise exception 'Name must not contain numbers.';
    end if;
    perform public.assert_authenticated(v_id);

    v_company_input := public.valid_text(p_company, 160, 'Company name');
    v_location := public.valid_text(p_location, 300, 'Location', true);
    v_photo_url := public.valid_url(p_photo_url, 'profile picture');

    if p_latitude is null or p_longitude is null
       or p_latitude::text in ('NaN', 'Infinity', '-Infinity')
       or p_longitude::text in ('NaN', 'Infinity', '-Infinity')
       or p_latitude < -90 or p_latitude > 90
       or p_longitude < -180 or p_longitude > 180 then
        raise exception 'Set a valid delivery location first.';
    end if;

    if v_vat <> '' and v_vat !~ '^[0-9]{9}$' then
        raise exception 'VAT number must be exactly 9 digits.';
    end if;

    -- The VAT number and company name the row will have once this save lands.
    select coalesce(nullif(v_vat, ''), u.vat_number),
           coalesce(nullif(v_company_input, ''), u.company_name)
    into v_vat, v_company
    from public.users u
    where u.id = v_id;

    -- A VAT number belongs to one company. Another account may only reuse it
    -- when it reports that same company name; otherwise the profile is not saved.
    if coalesce(v_vat, '') <> '' and exists (
        select 1
        from public.users o
        where o.vat_number = v_vat
          and o.id <> v_id
          and lower(trim(o.company_name)) <> lower(trim(coalesce(v_company, '')))
    ) then
        raise exception 'This VAT number is already registered to a different company.';
    end if;

    update public.users u
    set representative_name = coalesce(nullif(v_name, ''), u.representative_name),
        company_name = coalesce(nullif(v_company_input, ''), u.company_name),
        vat_number = coalesce(nullif(v_vat, ''), u.vat_number),
        location_address = coalesce(nullif(v_location, ''), u.location_address),
        location_latitude = case when coalesce(p_latitude, 0) <> 0 then p_latitude else u.location_latitude end,
        location_longitude = case when coalesce(p_longitude, 0) <> 0 then p_longitude else u.location_longitude end,
        photo_url = coalesce(nullif(v_photo_url, ''), u.photo_url)
    where u.id = v_id;
end;
$$;

drop function if exists public.get_profile(text);

-- Read side of the profile screen. The app has no Supabase auth session, so the
-- row is looked up by the uid the app keeps after login.
create or replace function public.get_profile(p_id text)
returns table (
    id text,
    phone_number text,
    role text,
    representative_name text,
    company_name text,
    vat_number text,
    location_address text,
    location_latitude double precision,
    location_longitude double precision,
    photo_url text,
    email text
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_authenticated(p_id);

    return query
    select u.id, u.phone_number, u.role,
           u.representative_name, u.company_name, u.vat_number,
           u.location_address, u.location_latitude, u.location_longitude,
           u.photo_url, u.email
    from public.users u
    where u.id = p_id;
end;
$$;

-- Saves or clears the optional email used for order receipts and status mails.
create or replace function public.set_contact_email(
    p_user_id text,
    p_email text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_email text := lower(trim(coalesce(p_email, '')));
begin
    perform public.enforce_rate_limit(
        'set_contact_email',
        public.request_client_ip() || '|' || v_user_id,
        10,
        3600
    );
    perform public.assert_authenticated(v_user_id);

    if v_email <> '' and (
        char_length(v_email) > 254
        or v_email !~ '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$'
    ) then
        raise exception 'Enter a valid email address, for example name@example.com.';
    end if;

    update public.users u
       set email = v_email
     where u.id = v_user_id;
end;
$$;

-- 5. Admin accounts -----------------------------------------------------
-- Only an existing ADMIN row may create another admin. New signups always get
-- CUSTOMER (see register_user), so the first admin must be promoted in SQL:
--   update public.users set role = 'ADMIN' where phone_number = '98XXXXXXXXXX';

drop function if exists public.create_admin(text, text, text);

create or replace function public.create_admin(
    p_admin_id text,
    p_phone text,
    p_password text
)
returns table (id text, phone_number text, role text)
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_phone text := trim(coalesce(p_phone, ''));
    v_id text;
    v_password text;
begin
    perform public.assert_authenticated(p_admin_id);

    if not exists (
        select 1 from public.users u
        where u.id = p_admin_id and u.role = 'ADMIN' and u.account_status = 'ACTIVE'
    ) then
        raise exception 'Only an admin can create admin accounts.';
    end if;

    perform public.enforce_rate_limit('create_admin', p_admin_id, 10, 3600);

    v_phone := public.valid_phone(p_phone);
    v_id := 'user_' || right(regexp_replace(v_phone, '\D', '', 'g'), 10);
    v_password := public.valid_password(p_password, 8);

    if exists (
        select 1 from public.users u
        where u.id = v_id
           or public.normalize_phone(u.phone_number) = v_phone
    ) then
        raise exception 'Could not create this account. Please check the details and try again.';
    end if;

    begin
        insert into public.users (id, phone_number, role, password_hash, created_at)
        values (
            v_id,
            v_phone,
            'ADMIN',
            crypt(v_password, gen_salt('bf')),
            (extract(epoch from now()) * 1000)::bigint
        );
    exception when unique_violation then
        raise exception 'Could not create this account. Please check the details and try again.';
    end;

    return query select u.id, u.phone_number, u.role from public.users u where u.id = v_id;
end;
$$;

grant execute on function public.register_user(text, text, text) to anon, authenticated;
grant execute on function public.verify_login(text, text) to anon, authenticated;
grant execute on function public.save_profile(text, text, text, text, text, text, double precision, double precision) to anon, authenticated;
grant execute on function public.get_profile(text) to anon, authenticated;
grant execute on function public.set_contact_email(text, text) to anon, authenticated;
grant execute on function public.create_admin(text, text, text) to anon, authenticated;

-- Deletes the caller's account together with its orders, chats, sessions and
-- other rows. The app asks for confirmation first; the server checks the live
-- session again and never deletes the last active admin account.
-- Closes the signed-in account. The password must be typed, so a stolen
-- session alone cannot close an account. The row, orders, invoices, chats and
-- payments stay for the shop records. Only the access stops: the status
-- trigger revokes every session, and every guard and login needs ACTIVE.
drop function if exists public.delete_account(text);

create or replace function public.delete_account(
    p_user_id text,
    p_password text
)
returns void
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_user public.users%rowtype;
begin
    perform public.assert_authenticated(v_user_id);
    perform public.enforce_rate_limit('delete_account', v_user_id, 5, 3600);

    select * into v_user from public.users u where u.id = v_user_id;
    if v_user.id is null then
        raise exception 'Account not found.';
    end if;
    if coalesce(v_user.account_status, 'ACTIVE') <> 'ACTIVE' then
        raise exception 'This account is already closed.';
    end if;

    if coalesce(v_user.password_hash, '') = ''
       or crypt(coalesce(p_password, ''), v_user.password_hash) is distinct from v_user.password_hash then
        raise exception 'Wrong password.';
    end if;

    if v_user.role = 'ADMIN' and not exists (
        select 1 from public.users u
        where u.id <> v_user_id and u.role = 'ADMIN' and u.account_status = 'ACTIVE'
    ) then
        raise exception 'You cannot delete the last admin account.';
    end if;

    -- Push tokens and reset codes must stop working with the access. Orders,
    -- invoices, chats, messages and payments are kept on purpose.
    delete from public.device_tokens d where d.user_id = v_user_id;
    delete from public.password_resets r where r.user_id = v_user_id;

    update public.users u
    set account_status = 'DELETED'
    where u.id = v_user_id;
end;
$$;

grant execute on function public.delete_account(text, text) to anon, authenticated;

-- 6. Catalog: brands, categories, grades --------------------------------
--
-- Managed from the admin panel. Reads are public because product filters and
-- the product form need the lists; every write goes through the functions
-- below, which require an ACTIVE ADMIN (the UI check alone is not security).

create table if not exists public.brands (
    id text primary key default gen_random_uuid()::text,
    name text not null,
    country_of_origin text not null default '',
    is_active boolean not null default true,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create unique index if not exists brands_name_key on public.brands (lower(name));

alter table public.brands add column if not exists version integer not null default 1;

create table if not exists public.categories (
    id text primary key default gen_random_uuid()::text,
    name text not null,
    is_brand_exclusive boolean not null default false,
    associated_brand_id text references public.brands (id),
    is_active boolean not null default true,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create unique index if not exists categories_name_key on public.categories (lower(name));
create index if not exists categories_brand_idx on public.categories (associated_brand_id);

alter table public.categories add column if not exists version integer not null default 1;

create table if not exists public.grades (
    id text primary key default gen_random_uuid()::text,
    name text not null,
    is_brand_exclusive boolean not null default false,
    associated_brand_id text references public.brands (id),
    is_active boolean not null default true,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create unique index if not exists grades_name_key on public.grades (lower(name));
create index if not exists grades_brand_idx on public.grades (associated_brand_id);

alter table public.grades add column if not exists version integer not null default 1;

alter table public.brands enable row level security;
alter table public.categories enable row level security;
alter table public.grades enable row level security;
revoke all on table public.brands, public.categories, public.grades from anon, authenticated;

-- Shared guard for every catalog write. SECURITY DEFINER so it can read users
-- even though clients have no table access.
create or replace function public.assert_admin(p_id text)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_authenticated(p_id);

    if not exists (
        select 1 from public.users u
        where u.id = p_id and u.role = 'ADMIN' and u.account_status = 'ACTIVE'
    ) then
        raise exception 'Only an admin can manage the catalog.';
    end if;
end;
$$;

-- Reads -------------------------------------------------------------------

drop function if exists public.list_brands();
create or replace function public.list_brands()
returns table (id text, name text, country_of_origin text, is_active boolean, version integer)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select b.id, b.name, b.country_of_origin, b.is_active, b.version
    from public.brands b
    order by b.is_active desc, lower(b.name);
$$;

drop function if exists public.list_categories();
create or replace function public.list_categories()
returns table (
    id text,
    name text,
    is_brand_exclusive boolean,
    associated_brand_id text,
    associated_brand_name text,
    is_active boolean,
    version integer
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select c.id, c.name, c.is_brand_exclusive, c.associated_brand_id, b.name, c.is_active, c.version
    from public.categories c
    left join public.brands b on b.id = c.associated_brand_id
    order by c.is_active desc, lower(c.name);
$$;

drop function if exists public.list_grades();
create or replace function public.list_grades()
returns table (
    id text,
    name text,
    is_brand_exclusive boolean,
    associated_brand_id text,
    associated_brand_name text,
    is_active boolean,
    version integer
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select g.id, g.name, g.is_brand_exclusive, g.associated_brand_id, b.name, g.is_active, g.version
    from public.grades g
    left join public.brands b on b.id = g.associated_brand_id
    order by g.is_active desc, lower(g.name);
$$;

-- Brands: create / update / deactivate ------------------------------------

create or replace function public.create_brand(
    p_admin_id text,
    p_name text,
    p_country text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text := public.valid_text(p_name, 100, 'Brand name');
    v_country text := public.valid_text(p_country, 100, 'Country');
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a brand name.';
    end if;

    if exists (select 1 from public.brands b where lower(b.name) = lower(v_name)) then
        raise exception 'A brand with this name already exists.';
    end if;

    insert into public.brands (name, country_of_origin)
    values (v_name, v_country);
end;
$$;

drop function if exists public.update_brand(text, text, text, text);

create or replace function public.update_brand(
    p_admin_id text,
    p_id text,
    p_name text,
    p_country text,
    p_expected_version integer
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text := public.valid_text(p_name, 100, 'Brand name');
    v_country text := public.valid_text(p_country, 100, 'Country');
    v_id text := public.valid_id(p_id, 'brand ID');
    v_version integer;
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a brand name.';
    end if;

    select b.version into v_version
      from public.brands b
     where b.id = v_id
       for update;

    if v_version is null then
        raise exception 'Brand not found.';
    end if;

    if p_expected_version is null or v_version <> p_expected_version then
        raise exception 'This brand was changed by another person. Reload and try again.';
    end if;

    if exists (
        select 1 from public.brands b
        where lower(b.name) = lower(v_name) and b.id <> v_id
    ) then
        raise exception 'A brand with this name already exists.';
    end if;

    update public.brands
    set name = v_name,
        country_of_origin = v_country,
        version = version + 1
    where id = v_id;
end;
$$;

create or replace function public.set_brand_active(
    p_admin_id text,
    p_id text,
    p_is_active boolean
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := public.valid_id(p_id, 'brand ID');
begin
    perform public.assert_admin(p_admin_id);

    update public.brands set is_active = coalesce(p_is_active, true) where id = v_id;

    if not found then
        raise exception 'Brand not found.';
    end if;
end;
$$;

-- Categories: create / update / deactivate -------------------------------

create or replace function public.create_category(
    p_admin_id text,
    p_name text,
    p_is_brand_exclusive boolean,
    p_brand_id text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text := public.valid_text(p_name, 100, 'Category name');
    v_exclusive boolean := coalesce(p_is_brand_exclusive, false);
    v_brand_id text := public.valid_optional_id(p_brand_id, 'brand ID');
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a category name.';
    end if;

    if v_exclusive then
        if v_brand_id is null then
            raise exception 'Select the brand this category belongs to.';
        end if;
        if not exists (select 1 from public.brands b where b.id = v_brand_id) then
            raise exception 'Brand not found.';
        end if;
    else
        v_brand_id := null;
    end if;

    if exists (select 1 from public.categories c where lower(c.name) = lower(v_name)) then
        raise exception 'A category with this name already exists.';
    end if;

    insert into public.categories (name, is_brand_exclusive, associated_brand_id)
    values (v_name, v_exclusive, v_brand_id);
end;
$$;

drop function if exists public.update_category(text, text, text, boolean, text);

create or replace function public.update_category(
    p_admin_id text,
    p_id text,
    p_name text,
    p_is_brand_exclusive boolean,
    p_brand_id text,
    p_expected_version integer
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text := public.valid_text(p_name, 100, 'Category name');
    v_exclusive boolean := coalesce(p_is_brand_exclusive, false);
    v_brand_id text := public.valid_optional_id(p_brand_id, 'brand ID');
    v_id text := public.valid_id(p_id, 'category ID');
    v_version integer;
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a category name.';
    end if;

    select c.version into v_version
      from public.categories c
     where c.id = v_id
       for update;

    if v_version is null then
        raise exception 'Category not found.';
    end if;

    if p_expected_version is null or v_version <> p_expected_version then
        raise exception 'This category was changed by another person. Reload and try again.';
    end if;

    if v_exclusive then
        if v_brand_id is null then
            raise exception 'Select the brand this category belongs to.';
        end if;
        if not exists (select 1 from public.brands b where b.id = v_brand_id) then
            raise exception 'Brand not found.';
        end if;
    else
        v_brand_id := null;
    end if;

    if exists (
        select 1 from public.categories c
        where lower(c.name) = lower(v_name) and c.id <> v_id
    ) then
        raise exception 'A category with this name already exists.';
    end if;

    update public.categories
    set name = v_name,
        is_brand_exclusive = v_exclusive,
        associated_brand_id = v_brand_id,
        version = version + 1
    where id = v_id;
end;
$$;

create or replace function public.set_category_active(
    p_admin_id text,
    p_id text,
    p_is_active boolean
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := public.valid_id(p_id, 'category ID');
begin
    perform public.assert_admin(p_admin_id);

    update public.categories set is_active = coalesce(p_is_active, true) where id = v_id;

    if not found then
        raise exception 'Category not found.';
    end if;
end;
$$;

-- Grades: create / update / deactivate ------------------------------------

create or replace function public.create_grade(
    p_admin_id text,
    p_name text,
    p_is_brand_exclusive boolean,
    p_brand_id text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text := public.valid_text(p_name, 100, 'Grade name');
    v_exclusive boolean := coalesce(p_is_brand_exclusive, false);
    v_brand_id text := public.valid_optional_id(p_brand_id, 'brand ID');
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a grade name.';
    end if;

    if v_exclusive then
        if v_brand_id is null then
            raise exception 'Select the brand this grade belongs to.';
        end if;
        if not exists (select 1 from public.brands b where b.id = v_brand_id) then
            raise exception 'Brand not found.';
        end if;
    else
        v_brand_id := null;
    end if;

    if exists (select 1 from public.grades g where lower(g.name) = lower(v_name)) then
        raise exception 'A grade with this name already exists.';
    end if;

    insert into public.grades (name, is_brand_exclusive, associated_brand_id)
    values (v_name, v_exclusive, v_brand_id);
end;
$$;

drop function if exists public.update_grade(text, text, text, boolean, text);

create or replace function public.update_grade(
    p_admin_id text,
    p_id text,
    p_name text,
    p_is_brand_exclusive boolean,
    p_brand_id text,
    p_expected_version integer
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text := public.valid_text(p_name, 100, 'Grade name');
    v_exclusive boolean := coalesce(p_is_brand_exclusive, false);
    v_brand_id text := public.valid_optional_id(p_brand_id, 'brand ID');
    v_id text := public.valid_id(p_id, 'grade ID');
    v_version integer;
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a grade name.';
    end if;

    select g.version into v_version
      from public.grades g
     where g.id = v_id
       for update;

    if v_version is null then
        raise exception 'Grade not found.';
    end if;

    if p_expected_version is null or v_version <> p_expected_version then
        raise exception 'This grade was changed by another person. Reload and try again.';
    end if;

    if v_exclusive then
        if v_brand_id is null then
            raise exception 'Select the brand this grade belongs to.';
        end if;
        if not exists (select 1 from public.brands b where b.id = v_brand_id) then
            raise exception 'Brand not found.';
        end if;
    else
        v_brand_id := null;
    end if;

    if exists (
        select 1 from public.grades g
        where lower(g.name) = lower(v_name) and g.id <> v_id
    ) then
        raise exception 'A grade with this name already exists.';
    end if;

    update public.grades
    set name = v_name,
        is_brand_exclusive = v_exclusive,
        associated_brand_id = v_brand_id,
        version = version + 1
    where id = v_id;
end;
$$;

create or replace function public.set_grade_active(
    p_admin_id text,
    p_id text,
    p_is_active boolean
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := public.valid_id(p_id, 'grade ID');
begin
    perform public.assert_admin(p_admin_id);

    update public.grades set is_active = coalesce(p_is_active, true) where id = v_id;

    if not found then
        raise exception 'Grade not found.';
    end if;
end;
$$;

grant execute on function public.list_brands() to anon, authenticated;
grant execute on function public.list_categories() to anon, authenticated;
grant execute on function public.list_grades() to anon, authenticated;
grant execute on function public.create_brand(text, text, text) to anon, authenticated;
grant execute on function public.update_brand(text, text, text, text, integer) to anon, authenticated;
grant execute on function public.set_brand_active(text, text, boolean) to anon, authenticated;
grant execute on function public.create_category(text, text, boolean, text) to anon, authenticated;
grant execute on function public.update_category(text, text, text, boolean, text, integer) to anon, authenticated;
grant execute on function public.set_category_active(text, text, boolean) to anon, authenticated;
grant execute on function public.create_grade(text, text, boolean, text) to anon, authenticated;
grant execute on function public.update_grade(text, text, text, boolean, text, integer) to anon, authenticated;
grant execute on function public.set_grade_active(text, text, boolean) to anon, authenticated;

-- 7. Products --------------------------------------------------------------
--
-- Products reference a brand, category and grade. A category or grade that is
-- exclusive to a brand can only be used for products of that brand.

create table if not exists public.products (
    id text primary key default gen_random_uuid()::text,
    name text not null,
    description text not null default '',
    -- Brand, category and grade are optional. A blank cell in an imported
    -- sheet is stored as null, so the product still saves.
    brand_id text references public.brands (id),
    category_id text references public.categories (id),
    grade_id text references public.grades (id),
    price numeric(12, 2) not null default 0 check (price >= 0),
    image_url text not null default '',
    is_active boolean not null default true,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists products_brand_idx on public.products (brand_id);
create index if not exists products_category_idx on public.products (category_id);
create index if not exists products_grade_idx on public.products (grade_id);
-- list_products returns rows in this order, so the index removes the sort.
create index if not exists products_active_name_idx
    on public.products (is_active desc, lower(name));

alter table public.products add column if not exists version integer not null default 1;
-- An older table allowed no blank brand, category or grade. Drop the rule so
-- the columns can hold null.
alter table public.products alter column brand_id drop not null;
alter table public.products alter column category_id drop not null;
alter table public.products alter column grade_id drop not null;

alter table public.products enable row level security;
revoke all on table public.products from anon, authenticated;

-- Stock lives in its own table so the admin and the storefront can follow it in
-- real time. Rows are written only through the admin-checked set_stock RPC;
-- reads are public so the app can stream changes from the Realtime publication.
create table if not exists public.inventory (
    product_id text primary key references public.products (id) on delete cascade,
    stock_quantity integer not null default 0 check (stock_quantity >= 0),
    updated_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

alter table public.inventory enable row level security;
revoke all on table public.inventory from anon, authenticated;
grant select on table public.inventory to anon, authenticated;

drop policy if exists "Inventory is publicly readable" on public.inventory;
create policy "Inventory is publicly readable"
    on public.inventory for select
    to anon, authenticated
    using (true);

-- Realtime delivery requires the table to be part of the supabase_realtime
-- publication. The guards make the script safe to run more than once and on a
-- plain PostgreSQL instance where the publication does not exist.
do $$
begin
    if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
       and not exists (
           select 1 from pg_publication_tables
           where pubname = 'supabase_realtime'
             and schemaname = 'public'
             and tablename = 'inventory'
       ) then
        alter publication supabase_realtime add table public.inventory;
    end if;
end;
$$;

-- Shared validation for create/update: the three relations must exist and an
-- exclusive category/grade must belong to the selected brand.
create or replace function public.assert_product_relations(
    p_brand_id text,
    p_category_id text,
    p_grade_id text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    if p_brand_id is not null
       and not exists (select 1 from public.brands b where b.id = p_brand_id) then
        raise exception 'Brand not found.';
    end if;

    if p_category_id is not null then
        if not exists (select 1 from public.categories c where c.id = p_category_id) then
            raise exception 'Category not found.';
        end if;

        if exists (
            select 1 from public.categories c
            where c.id = p_category_id
              and c.is_brand_exclusive
              and c.associated_brand_id is distinct from p_brand_id
        ) then
            raise exception 'The selected category is exclusive to another brand.';
        end if;
    end if;

    if p_grade_id is not null then
        if not exists (select 1 from public.grades g where g.id = p_grade_id) then
            raise exception 'Grade not found.';
        end if;

        if exists (
            select 1 from public.grades g
            where g.id = p_grade_id
              and g.is_brand_exclusive
              and g.associated_brand_id is distinct from p_brand_id
        ) then
            raise exception 'The selected grade is exclusive to another brand.';
        end if;
    end if;
end;
$$;

-- The return type gained stock_quantity, so recreate instead of replace.
drop function if exists public.list_products();

create function public.list_products()
returns table (
    id text,
    name text,
    description text,
    brand_id text,
    brand_name text,
    category_id text,
    category_name text,
    grade_id text,
    grade_name text,
    price numeric,
    image_url text,
    is_active boolean,
    stock_quantity integer,
    version integer
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select p.id, p.name, p.description,
           coalesce(p.brand_id, ''), coalesce(b.name, ''),
           coalesce(p.category_id, ''), coalesce(c.name, ''),
           coalesce(p.grade_id, ''), coalesce(g.name, ''),
           p.price, p.image_url, p.is_active,
           coalesce(i.stock_quantity, 0),
           p.version
    from public.products p
    left join public.brands b on b.id = p.brand_id
    left join public.categories c on c.id = p.category_id
    left join public.grades g on g.id = p.grade_id
    left join public.inventory i on i.product_id = p.id
    order by p.is_active desc, lower(p.name);
$$;

-- The parameter list gained p_stock_quantity, so drop the old signature rather
-- than leaving two overloads behind.
drop function if exists public.create_product(text, text, text, text, text, text, numeric, text);

create or replace function public.create_product(
    p_admin_id text,
    p_name text,
    p_description text,
    p_brand_id text,
    p_category_id text,
    p_grade_id text,
    p_price numeric,
    p_image_url text,
    p_stock_quantity integer default 0
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text := public.valid_text(p_name, 150, 'Product name');
    v_description text := public.valid_text(p_description, 2000, 'Description', true);
    v_brand_id text := public.valid_optional_id(p_brand_id, 'brand ID');
    v_category_id text := public.valid_optional_id(p_category_id, 'category ID');
    v_grade_id text := public.valid_optional_id(p_grade_id, 'grade ID');
    v_price numeric := public.valid_amount(p_price, 'Price');
    v_image_url text := public.valid_url(p_image_url, 'product image');
    v_stock integer := coalesce(p_stock_quantity, 0);
    v_product_id text;
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a product name.';
    end if;

    if v_stock < 0 or v_stock > 1000000 then
        raise exception 'Stock must be between 0 and 1000000.';
    end if;

    perform public.assert_product_relations(v_brand_id, v_category_id, v_grade_id);

    insert into public.products (
        name, description, brand_id, category_id, grade_id, price, image_url
    )
    values (
        v_name,
        v_description,
        v_brand_id,
        v_category_id,
        v_grade_id,
        v_price,
        v_image_url
    )
    returning id into v_product_id;

    insert into public.inventory (product_id, stock_quantity, updated_at)
    values (v_product_id, v_stock, (extract(epoch from now()) * 1000)::bigint);
end;
$$;

drop function if exists public.update_product(text, text, text, text, text, text, text, numeric, text);

create or replace function public.update_product(
    p_admin_id text,
    p_id text,
    p_name text,
    p_description text,
    p_brand_id text,
    p_category_id text,
    p_grade_id text,
    p_price numeric,
    p_image_url text,
    p_expected_version integer
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text := public.valid_text(p_name, 150, 'Product name');
    v_description text := public.valid_text(p_description, 2000, 'Description', true);
    v_brand_id text := public.valid_optional_id(p_brand_id, 'brand ID');
    v_category_id text := public.valid_optional_id(p_category_id, 'category ID');
    v_grade_id text := public.valid_optional_id(p_grade_id, 'grade ID');
    v_price numeric := public.valid_amount(p_price, 'Price');
    v_image_url text := public.valid_url(p_image_url, 'product image');
    v_id text := public.valid_id(p_id, 'product ID');
    v_version integer;
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a product name.';
    end if;

    select p.version into v_version
      from public.products p
     where p.id = v_id
       for update;

    if v_version is null then
        raise exception 'Product not found.';
    end if;

    if p_expected_version is null or v_version <> p_expected_version then
        raise exception 'This product was changed by another person. Reload and try again.';
    end if;

    perform public.assert_product_relations(v_brand_id, v_category_id, v_grade_id);

    update public.products
    set name = v_name,
        description = v_description,
        brand_id = v_brand_id,
        category_id = v_category_id,
        grade_id = v_grade_id,
        price = v_price,
        image_url = v_image_url,
        version = version + 1
    where id = v_id;
end;
$$;

create or replace function public.set_product_active(
    p_admin_id text,
    p_id text,
    p_is_active boolean
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := public.valid_id(p_id, 'product ID');
begin
    perform public.assert_admin(p_admin_id);

    update public.products set is_active = coalesce(p_is_active, true) where id = v_id;

    if not found then
        raise exception 'Product not found.';
    end if;
end;
$$;

create or replace function public.set_stock(
    p_admin_id text,
    p_product_id text,
    p_quantity integer
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_product_id text := public.valid_id(p_product_id, 'product ID');
begin
    perform public.assert_admin(p_admin_id);

    if not exists (select 1 from public.products p where p.id = v_product_id) then
        raise exception 'Product not found.';
    end if;

    if p_quantity is null or p_quantity < 0 or p_quantity > 1000000 then
        raise exception 'Stock must be between 0 and 1000000.';
    end if;

    insert into public.inventory (product_id, stock_quantity, updated_at)
    values (v_product_id, p_quantity, (extract(epoch from now()) * 1000)::bigint)
    on conflict (product_id) do update
        set stock_quantity = excluded.stock_quantity,
            updated_at = excluded.updated_at;
end;
$$;

grant execute on function public.list_products() to anon, authenticated;
grant execute on function public.create_product(text, text, text, text, text, text, numeric, text, integer) to anon, authenticated;
grant execute on function public.update_product(text, text, text, text, text, text, text, numeric, text, integer) to anon, authenticated;
grant execute on function public.set_product_active(text, text, boolean) to anon, authenticated;
grant execute on function public.set_stock(text, text, integer) to anon, authenticated;

-- 8. Profile picture storage --------------------------------------------
--
-- Every bucket is private. The app stores the stable object URL and swaps it
-- for a short-lived signed URL before showing the picture. A user may write
-- only their own folder; reads are limited to the owner and admins.

insert into storage.buckets (id, name, public)
values ('profile_pictures', 'profile_pictures', false)
on conflict (id) do update set public = false;

drop policy if exists "Profile pictures are publicly readable" on storage.objects;
drop policy if exists "Profile pictures are readable" on storage.objects;
drop policy if exists "Profile pictures can be uploaded" on storage.objects;
drop policy if exists "Profile pictures can be replaced" on storage.objects;
drop policy if exists "Profile pictures can be deleted" on storage.objects;
create policy "Profile pictures are readable"
    on storage.objects for select
    to anon, authenticated
    using (bucket_id = 'profile_pictures'
           and public.storage_can_read(bucket_id, name));
create policy "Profile pictures can be uploaded"
    on storage.objects for insert
    to anon, authenticated
    with check (bucket_id = 'profile_pictures'
                and public.storage_can_write(bucket_id, name));
create policy "Profile pictures can be replaced"
    on storage.objects for update
    to anon, authenticated
    using (bucket_id = 'profile_pictures'
           and public.storage_can_write(bucket_id, name))
    with check (bucket_id = 'profile_pictures'
                and public.storage_can_write(bucket_id, name));
create policy "Profile pictures can be deleted"
    on storage.objects for delete
    to anon, authenticated
    using (bucket_id = 'profile_pictures'
           and public.storage_can_write(bucket_id, name));

-- 9. Product image storage -----------------------------------------------

insert into storage.buckets (id, name, public)
values ('product_images', 'product_images', false)
on conflict (id) do update set public = false;

drop policy if exists "Product images are publicly readable" on storage.objects;
drop policy if exists "Product images are readable" on storage.objects;
drop policy if exists "Product images can be uploaded" on storage.objects;
drop policy if exists "Product images can be replaced" on storage.objects;
drop policy if exists "Product images can be deleted" on storage.objects;
create policy "Product images are readable"
    on storage.objects for select
    to anon, authenticated
    using (bucket_id = 'product_images'
           and public.storage_can_read(bucket_id, name));
create policy "Product images can be uploaded"
    on storage.objects for insert
    to anon, authenticated
    with check (bucket_id = 'product_images'
                and public.storage_can_write(bucket_id, name));
create policy "Product images can be replaced"
    on storage.objects for update
    to anon, authenticated
    using (bucket_id = 'product_images'
           and public.storage_can_write(bucket_id, name))
    with check (bucket_id = 'product_images'
                and public.storage_can_write(bucket_id, name));
create policy "Product images can be deleted"
    on storage.objects for delete
    to anon, authenticated
    using (bucket_id = 'product_images'
           and public.storage_can_write(bucket_id, name));

-- 10. Invoices ------------------------------------------------------------
--
-- One row per invoice an admin issues to a customer. Customers read only their
-- own rows through list_invoices; admins create rows through create_invoice.
-- The invoice picture itself lives in the public `invoices` bucket.

create table if not exists public.invoices (
    id text primary key default gen_random_uuid()::text,
    user_id text not null references public.users (id) on delete cascade,
    invoice_number text not null default '',
    title text not null default '',
    amount numeric(12, 2) not null default 0 check (amount >= 0),
    image_url text not null default '',
    issued_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists invoices_user_idx
    on public.invoices (user_id, issued_at desc);

alter table public.invoices enable row level security;
revoke all on table public.invoices from anon, authenticated;

create or replace function public.list_invoices(p_user_id text)
returns table (
    id text,
    invoice_number text,
    title text,
    amount numeric,
    image_url text,
    issued_at bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_authenticated(p_user_id);

    return query
    select i.id, i.invoice_number, i.title, i.amount, i.image_url, i.issued_at
    from public.invoices i
    where i.user_id = p_user_id
    order by i.issued_at desc, i.created_at desc;
end;
$$;

create or replace function public.create_invoice(
    p_admin_id text,
    p_user_id text,
    p_invoice_number text,
    p_title text,
    p_amount numeric,
    p_image_url text,
    p_issued_at bigint default null
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_user_id text := public.valid_id(p_user_id, 'customer ID');
    v_number text := public.valid_text(p_invoice_number, 80, 'Invoice number');
    v_title text := public.valid_text(p_title, 160, 'Invoice title');
    v_amount numeric := public.valid_amount(p_amount, 'Invoice amount');
    v_image_url text := public.valid_url(p_image_url, 'invoice image');
    v_issued_at bigint;
begin
    perform public.assert_admin(p_admin_id);

    if not exists (select 1 from public.users u where u.id = v_user_id) then
        raise exception 'Customer not found.';
    end if;

    if p_issued_at is not null and (p_issued_at < 0 or p_issued_at > 9999999999999) then
        raise exception 'Enter a valid invoice date.';
    end if;
    v_issued_at := coalesce(nullif(p_issued_at, 0), (extract(epoch from now()) * 1000)::bigint);

    insert into public.invoices (
        user_id, invoice_number, title, amount, image_url, issued_at
    )
    values (
        v_user_id,
        v_number,
        v_title,
        v_amount,
        v_image_url,
        v_issued_at
    );
end;
$$;

grant execute on function public.list_invoices(text) to anon, authenticated;
grant execute on function public.create_invoice(text, text, text, text, numeric, text, bigint) to anon, authenticated;

-- 11. Invoice image storage ------------------------------------------------

insert into storage.buckets (id, name, public)
values ('invoices', 'invoices', false)
on conflict (id) do update set public = false;

drop policy if exists "Invoice images are publicly readable" on storage.objects;
drop policy if exists "Invoice images are readable" on storage.objects;
drop policy if exists "Invoice images can be uploaded" on storage.objects;
drop policy if exists "Invoice images can be replaced" on storage.objects;
drop policy if exists "Invoice images can be deleted" on storage.objects;
create policy "Invoice images are readable"
    on storage.objects for select
    to anon, authenticated
    using (bucket_id = 'invoices'
           and public.storage_can_read(bucket_id, name));
create policy "Invoice images can be uploaded"
    on storage.objects for insert
    to anon, authenticated
    with check (bucket_id = 'invoices'
                and public.storage_can_write(bucket_id, name));
create policy "Invoice images can be replaced"
    on storage.objects for update
    to anon, authenticated
    using (bucket_id = 'invoices'
           and public.storage_can_write(bucket_id, name))
    with check (bucket_id = 'invoices'
                and public.storage_can_write(bucket_id, name));
create policy "Invoice images can be deleted"
    on storage.objects for delete
    to anon, authenticated
    using (bucket_id = 'invoices'
           and public.storage_can_write(bucket_id, name));

-- 12. Orders --------------------------------------------------------------
--
-- One row per customer order. Customers read only their own rows through
-- list_my_orders. Admins read a day's unfinished orders through
-- list_orders_for_admin and move them along, or attach the invoice image
-- (kept in the private `invoices` bucket), through admin-checked RPCs.

create table if not exists public.orders (
    id text primary key default gen_random_uuid()::text,
    order_number text not null unique,
    user_id text not null references public.users (id) on delete cascade,
    -- The order moves through this chain only:
    -- ORDER_RECEIVED -> PACKING -> ON_DELIVERY_ROUTE -> DELIVERED -> COMPLETED.
    -- An admin may park it on PAYMENT_PENDING at any point before DELIVERED,
    -- which shows the shop's bank QR code to the customer. From there it goes
    -- on to PACKING. Admins may advance up to DELIVERED; only the customer may
    -- complete it.
    status text not null default 'ORDER_RECEIVED',
    total numeric(12, 2) not null default 0 check (total >= 0),
    summary text not null default '',
    delivery_zone text not null default '',
    delivery_address text not null default '',
    delivery_fee numeric(12, 2) not null default 0 check (delivery_fee >= 0),
    invoice_url text not null default '',
    -- Transport company's bill, kept only for deliveries outside the valley.
    bilty_url text not null default '',
    ordered_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
    completed_at bigint,
    updated_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

alter table public.orders
    add column if not exists bilty_url text not null default '';
alter table public.orders
    add column if not exists delivery_zone text not null default '';
alter table public.orders
    add column if not exists delivery_address text not null default '';
alter table public.orders
    add column if not exists delivery_fee numeric(12, 2) not null default 0;
-- Client-generated key that makes a retried place_order call return the same
-- order instead of creating a duplicate one.
alter table public.orders
    add column if not exists idempotency_key text not null default '';
-- The customer may cancel before dispatch and must write a reason. Both stay
-- on the order so the shop can read why it was cancelled.
alter table public.orders
    add column if not exists cancel_reason text not null default '';
alter table public.orders
    add column if not exists cancelled_at bigint;

-- Migrate rows written before the status machine existed, then enforce it.
alter table public.orders drop constraint if exists orders_status_check;

update public.orders
   set status = case status
       when 'Processing Payment' then 'ORDER_RECEIVED'
       when 'Received' then 'ORDER_RECEIVED'
       when 'Item Not in Stock' then 'ORDER_RECEIVED'
       when 'Packing' then 'PACKING'
       when 'Ready for Delivery' then 'ON_DELIVERY_ROUTE'
       when 'On Route' then 'ON_DELIVERY_ROUTE'
       when 'Complete' then 'COMPLETED'
       else status
   end
 where status in (
     'Processing Payment', 'Received', 'Item Not in Stock', 'Packing',
     'Ready for Delivery', 'On Route', 'Complete'
 );

alter table public.orders alter column status set default 'ORDER_RECEIVED';

alter table public.orders add constraint orders_status_check
    check (status in (
        'INQUIRY',
        'QUOTED',
        'ORDER_RECEIVED',
        'PAYMENT_PENDING',
        'PACKING',
        'ON_DELIVERY_ROUTE',
        'DELIVERED',
        'COMPLETED',
        'REFUNDED',
        'CANCELLED'
    ));

create index if not exists orders_user_idx
    on public.orders (user_id, ordered_at desc);
create unique index if not exists orders_user_idempotency_key
    on public.orders (user_id, idempotency_key)
    where idempotency_key <> '';

create index if not exists orders_day_idx
    on public.orders (ordered_at desc, status);
-- Admin order history pages newest first by ordered_at, then id.
create index if not exists orders_recent_idx
    on public.orders (ordered_at desc, id desc);
-- The admin day list reads only unfinished orders by ordered_at range. A small
-- partial index avoids walking completed orders for every date range.
create index if not exists orders_open_day_idx
    on public.orders (ordered_at, id)
    where status not in ('COMPLETED', 'REFUNDED', 'CANCELLED');

alter table public.orders enable row level security;
revoke all on table public.orders from anon, authenticated;

-- One row per product line on an order. Written only by place_order, inside the
-- same transaction that reserves stock, so an order can never be half-created.
create table if not exists public.order_items (
    id text primary key default gen_random_uuid()::text,
    order_id text not null references public.orders (id) on delete cascade,
    product_id text not null references public.products (id) on delete restrict,
    product_name text not null,
    unit_price numeric(12, 2) not null check (unit_price >= 0),
    quantity integer not null check (quantity > 0),
    line_total numeric(12, 2) not null check (line_total >= 0),
    unique (order_id, product_id)
);

create index if not exists order_items_order_idx
    on public.order_items (order_id);

alter table public.order_items enable row level security;
revoke all on table public.order_items from anon, authenticated;

drop function if exists public.list_my_orders(text);
drop function if exists public.list_my_orders(text, integer, integer);

create or replace function public.list_my_orders(
    p_user_id text,
    p_limit integer default 20,
    p_offset integer default 0
)
returns table (
    id text,
    order_number text,
    status text,
    total numeric,
    summary text,
    delivery_zone text,
    delivery_address text,
    delivery_fee numeric,
    invoice_url text,
    bilty_url text,
    ordered_at bigint,
    completed_at bigint,
    cancel_reason text
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_limit integer := least(greatest(coalesce(p_limit, 20), 1), 100);
    v_offset integer := greatest(coalesce(p_offset, 0), 0);
begin
    perform public.assert_authenticated(p_user_id);

    return query
    select o.id, o.order_number, o.status, o.total, o.summary,
           o.delivery_zone, o.delivery_address, o.delivery_fee,
           o.invoice_url, o.bilty_url, o.ordered_at, o.completed_at,
           o.cancel_reason
    from public.orders o
    where o.user_id = p_user_id
    order by o.ordered_at desc, o.id desc
    limit v_limit offset v_offset;
end;
$$;

drop function if exists public.list_orders_for_admin(text, bigint, bigint);
drop function if exists public.list_orders_for_admin(text, bigint, bigint, integer, integer);

create or replace function public.list_orders_for_admin(
    p_admin_id text,
    p_from bigint,
    p_to bigint,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table (
    id text,
    order_number text,
    status text,
    total numeric,
    summary text,
    delivery_zone text,
    delivery_address text,
    delivery_fee numeric,
    invoice_url text,
    bilty_url text,
    ordered_at bigint,
    completed_at bigint,
    cancel_reason text
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_from bigint := coalesce(p_from, 0);
    v_to bigint := coalesce(p_to, 0);
    v_limit integer := least(greatest(coalesce(p_limit, 50), 1), 100);
    v_offset integer := greatest(coalesce(p_offset, 0), 0);
begin
    perform public.assert_admin(p_admin_id);

    if v_from < 0 or v_to < 0 or v_to < v_from then
        raise exception 'Invalid order date range.';
    end if;

    return query
        select o.id, o.order_number, o.status, o.total, o.summary,
               o.delivery_zone, o.delivery_address, o.delivery_fee,
               o.invoice_url, o.bilty_url, o.ordered_at, o.completed_at,
               o.cancel_reason
        from public.orders o
        where o.ordered_at >= v_from
          and o.ordered_at < v_to
          and o.status not in ('COMPLETED', 'REFUNDED', 'CANCELLED')
        order by o.ordered_at asc, o.id asc
        limit v_limit offset v_offset;
end;
$$;

drop function if exists public.list_all_orders_for_admin(text, text);
drop function if exists public.list_all_orders_for_admin(text, text, integer, integer);

-- Every order ever placed, newest first, for the admin order history. A blank
-- p_search returns everything; otherwise order number, summary, customer name
-- and phone number are matched.
create or replace function public.list_all_orders_for_admin(
    p_admin_id text,
    p_search text default '',
    p_limit integer default 20,
    p_offset integer default 0
)
returns table (
    id text,
    order_number text,
    status text,
    total numeric,
    summary text,
    delivery_zone text,
    delivery_address text,
    delivery_fee numeric,
    invoice_url text,
    bilty_url text,
    ordered_at bigint,
    completed_at bigint,
    cancel_reason text,
    customer_name text,
    customer_phone text
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_term text := public.valid_text(p_search, 100, 'Search text');
    v_search text := '%' || lower(trim(coalesce(p_search, ''))) || '%';
    v_limit integer := least(greatest(coalesce(p_limit, 20), 1), 100);
    v_offset integer := greatest(coalesce(p_offset, 0), 0);
begin
    perform public.assert_admin(p_admin_id);

    v_search := '%' || lower(v_term) || '%';

    return query
        select o.id, o.order_number, o.status, o.total, o.summary,
               o.delivery_zone, o.delivery_address, o.delivery_fee,
               o.invoice_url, o.bilty_url, o.ordered_at, o.completed_at,
               o.cancel_reason,
               coalesce(
                   nullif(trim(coalesce(u.company_name, '')), ''),
                   nullif(trim(coalesce(u.representative_name, '')), ''),
                   u.phone_number
               ) as customer_name,
               u.phone_number as customer_phone
        from public.orders o
        join public.users u on u.id = o.user_id
        where v_term = ''
           or lower(o.order_number) like v_search
           or lower(o.summary) like v_search
           or lower(coalesce(u.company_name, '')) like v_search
           or lower(coalesce(u.representative_name, '')) like v_search
           or lower(u.phone_number) like v_search
        order by o.ordered_at desc, o.id desc
        limit v_limit offset v_offset;
end;
$$;

-- Creates an order, its lines and its stock reservation as one transaction.
-- Inventory rows are locked with FOR UPDATE in product-id order (deterministic,
-- so concurrent checkouts cannot deadlock), stock is checked and decremented
-- before anything becomes visible, and the total is priced from the products
-- table rather than trusted from the client.
drop function if exists public.create_order(text, numeric, text, text);

drop function if exists public.place_order(text, jsonb, text, text, numeric);

drop function if exists public.place_order(text, jsonb, text, text, numeric, text);

create or replace function public.place_order(
    p_user_id text,
    p_items jsonb,
    p_delivery_zone text default '',
    p_delivery_address text default '',
    p_delivery_fee numeric default 0,
    p_idempotency_key text default ''
)
returns table (
    id text,
    order_number text,
    status text,
    total numeric
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := gen_random_uuid()::text;
    v_number text;
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_items_total numeric := 0;
    v_delivery_fee numeric;
    v_delivery_zone text;
    v_delivery_address text;
    v_user_id text;
    v_total numeric;
    v_summary text := '';
    v_item record;
    v_existing record;
    v_stock integer;
    v_requested integer;
    v_idempotency_key text := trim(coalesce(p_idempotency_key, ''));
begin
    v_user_id := trim(coalesce(p_user_id, ''));
    perform public.enforce_rate_limit(
        'place_order',
        public.request_client_ip() || '|' || left(v_user_id, 128),
        20,
        60
    );

    v_user_id := public.valid_id(p_user_id, 'user ID');
    perform public.assert_authenticated(v_user_id);
    v_delivery_zone := public.valid_text(p_delivery_zone, 40, 'Delivery zone');
    v_delivery_address := public.valid_text(p_delivery_address, 300, 'Delivery address', true);
    v_delivery_fee := round(public.valid_amount(p_delivery_fee, 'Delivery fee'), 2);

    if v_idempotency_key <> '' and (
        char_length(v_idempotency_key) < 8
        or char_length(v_idempotency_key) > 128
        or v_idempotency_key !~ '^[A-Za-z0-9_-]+$'
    ) then
        raise exception 'Invalid order request key.';
    end if;

    if v_delivery_zone not in ('', 'InsideValley', 'OutsideValley') then
        raise exception 'Choose a delivery zone.';
    end if;

    if not exists (select 1 from public.users u where u.id = v_user_id) then
        raise exception 'Customer not found.';
    end if;

    if p_items is null
       or jsonb_typeof(p_items) <> 'array'
       or jsonb_array_length(p_items) = 0 then
        raise exception 'Your cart is empty.';
    end if;

    if jsonb_array_length(p_items) > 100 then
        raise exception 'Your cart has too many items.';
    end if;

    if exists (
        select 1 from jsonb_array_elements(p_items) e
        where jsonb_typeof(e) <> 'object'
           or jsonb_typeof(e -> 'product_id') <> 'string'
           or (e ->> 'product_id') !~ '^[A-Za-z0-9_][A-Za-z0-9_.:@+-]*$'
           or char_length(e ->> 'product_id') > 128
    ) then
        raise exception 'Invalid product in your cart.';
    end if;

    if exists (
        select 1 from jsonb_array_elements(p_items) e
        where jsonb_typeof(e -> 'quantity') <> 'number'
           or (e ->> 'quantity') !~ '^[0-9]{1,7}$'
           or (e ->> 'quantity')::integer < 1
           or (e ->> 'quantity')::integer > 1000000
    ) then
        raise exception 'Order quantities must be whole numbers from 1 to 1000000.';
    end if;

    -- Reject duplicate products and malformed quantities up front.
    if exists (
        select 1 from jsonb_array_elements(p_items) e
        group by (e ->> 'product_id')
        having count(*) > 1
    ) then
        raise exception 'Each product may appear only once in an order.';
    end if;

    v_requested := jsonb_array_length(p_items);

    if (
        select count(*) from public.products p
        where p.is_active
          and p.id in (select e ->> 'product_id' from jsonb_array_elements(p_items) e)
    ) <> v_requested then
        raise exception 'One or more products are no longer available.';
    end if;

    -- A retried request with the same key returns the order it already made,
    -- so a timeout or double tap cannot reserve stock or create a second order.
    if v_idempotency_key <> '' then
        select o.id, o.order_number, o.status, o.total into v_existing
        from public.orders o
        where o.user_id = v_user_id
          and o.idempotency_key = v_idempotency_key
        limit 1;
        if v_existing.id is not null then
            return query
            select v_existing.id, v_existing.order_number, v_existing.status, v_existing.total;
            return;
        end if;
    end if;

    -- The order number uses the shop's local (Nepal) business day so it matches
    -- the date shown in the app. Stored timestamps stay UTC epoch milliseconds.
    v_number := 'ORD-' || to_char(timezone('Asia/Kathmandu', now()), 'YYYYMMDD') || '-' ||
                upper(substr(replace(v_id, '-', ''), 1, 6));

    -- The header exists while lines are written; the total and summary are set
    -- after the reservation loop below, all inside this same transaction.
    begin
        insert into public.orders (
            id, order_number, user_id, status, total, summary,
            delivery_zone, delivery_address, delivery_fee,
            ordered_at, updated_at, idempotency_key
        )
        values (
            v_id,
            v_number,
            v_user_id,
            'ORDER_RECEIVED',
            0,
            '',
            v_delivery_zone,
            v_delivery_address,
            v_delivery_fee,
            v_now,
            v_now,
            v_idempotency_key
        );
    exception when unique_violation then
        -- Two requests with the same key raced each other. The unique index
        -- stopped the second one before it touched stock; return the winner.
        if v_idempotency_key <> '' then
            select o.id, o.order_number, o.status, o.total into v_existing
            from public.orders o
            where o.user_id = v_user_id
              and o.idempotency_key = v_idempotency_key
            limit 1;
            if v_existing.id is not null then
                return query
                select v_existing.id, v_existing.order_number, v_existing.status, v_existing.total;
                return;
            end if;
        end if;
        raise;
    end;

    -- Lock every inventory row first, in a stable order.
    perform 1
      from public.inventory i
      join public.products p on p.id = i.product_id
     where p.id in (select e ->> 'product_id' from jsonb_array_elements(p_items) e)
     order by i.product_id
       for update of i;

    -- Each line is priced on the server. A running deal gives the lowest
    -- final price for the product; get_product_price also checks the dates.
    for v_item in
        select p.id,
               p.name,
               coalesce(pp.final_price, p.price) as price,
               (e ->> 'quantity')::integer as quantity
          from jsonb_array_elements(p_items) e
          join public.products p on p.id = e ->> 'product_id'
          left join lateral public.get_product_price(p.id) pp on true
         order by p.id
    loop
        select i.stock_quantity into v_stock
          from public.inventory i
         where i.product_id = v_item.id;

        if v_stock is null then
            raise exception 'Stock is not tracked for %.', v_item.name;
        end if;

        if v_stock < v_item.quantity then
            raise exception 'Only % left in stock for %.', v_stock, v_item.name;
        end if;

        update public.inventory
           set stock_quantity = stock_quantity - v_item.quantity,
               updated_at = v_now
         where product_id = v_item.id;

        insert into public.order_items (
            order_id, product_id, product_name, unit_price, quantity, line_total
        )
        values (
            v_id,
            v_item.id,
            v_item.name,
            v_item.price,
            v_item.quantity,
            round(v_item.price * v_item.quantity, 2)
        );

        v_items_total := v_items_total + round(v_item.price * v_item.quantity, 2);
        v_summary := v_summary
            || case when v_summary = '' then '' else ', ' end
            || v_item.quantity || ' × ' || v_item.name;
    end loop;

    v_total := round(v_items_total + v_delivery_fee, 2);

    update public.orders o
       set total = v_total,
           summary = v_summary
     where o.id = v_id;

    -- Tell the customer the order is in and which status it has. The push
    -- webhook sends this to the phone, so no app process is needed.
    insert into public.notifications (user_id, title, body, kind, order_id)
    values (
        v_user_id,
        'Order ' || v_number,
        'Your order was received. Total Rs ' || v_total || '. We will message you at each step.',
        'ORDER',
        v_id
    );

    return query select v_id, v_number, 'ORDER_RECEIVED'::text, v_total;
end;
$$;

-- Admins move an order exactly one step forward. DELIVERED is their last step;
-- COMPLETED is reserved for complete_order, which the customer calls.
create or replace function public.advance_order_status(
    p_admin_id text,
    p_order_id text,
    p_status text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_current text;
    v_next text;
    v_order_id text := public.valid_id(p_order_id, 'order ID');
    v_status text := upper(trim(coalesce(p_status, '')));
begin
    perform public.assert_admin(p_admin_id);

    if v_status not in (
        'ORDER_RECEIVED', 'PAYMENT_PENDING', 'PACKING',
        'ON_DELIVERY_ROUTE', 'DELIVERED', 'COMPLETED'
    ) then
        raise exception 'Unknown order status.';
    end if;

    if v_status = 'COMPLETED' then
        raise exception 'Only the customer can complete a delivered order.';
    end if;

    select o.status into v_current
      from public.orders o
     where o.id = v_order_id
       for update;

    if v_current is null then
        raise exception 'Order not found.';
    end if;

    -- Asking for payment is a side step: it may be applied to any order that
    -- is not delivered yet, and it comes back to the normal chain at PACKING.
    if v_status = 'PAYMENT_PENDING' then
        if v_current in ('DELIVERED', 'COMPLETED') then
            raise exception 'Payment cannot be requested after delivery.';
        end if;
        if v_current = 'PAYMENT_PENDING' then
            raise exception 'This order is already waiting for payment.';
        end if;

        update public.orders
           set status = 'PAYMENT_PENDING',
               updated_at = v_now
         where id = v_order_id;
        return;
    end if;

    v_next := case v_current
        when 'ORDER_RECEIVED' then 'PACKING'
        when 'PAYMENT_PENDING' then 'PACKING'
        when 'PACKING' then 'ON_DELIVERY_ROUTE'
        when 'ON_DELIVERY_ROUTE' then 'DELIVERED'
        else null
    end;

    if v_next is null then
        if v_current = 'DELIVERED' then
            raise exception 'Waiting for the customer to confirm delivery.';
        end if;
        raise exception 'This order is already completed.';
    end if;

    if v_status is distinct from v_next then
        raise exception 'Order status must move from % to %.', v_current, v_next;
    end if;

    update public.orders
       set status = v_next,
           updated_at = v_now
     where id = v_order_id;
end;
$$;

-- The customer's only status action: confirming a delivered order.
create or replace function public.complete_order(
    p_user_id text,
    p_order_id text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_order_id text := public.valid_id(p_order_id, 'order ID');
begin
    perform public.assert_authenticated(v_user_id);
    update public.orders
       set status = 'COMPLETED',
           completed_at = v_now,
           updated_at = v_now
     where id = v_order_id
       and user_id = v_user_id
       and status = 'DELIVERED';

    if not found then
        raise exception 'Only your own delivered order can be completed.';
    end if;
end;
$$;

-- The customer cancels an order that has not left the shop yet and writes
-- the reason. Reserved stock goes back once. A paid order waits for the
-- shop's refund instead.
create or replace function public.cancel_order(
    p_user_id text,
    p_order_id text,
    p_reason text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_order_id text := public.valid_id(p_order_id, 'order ID');
    v_reason text := public.valid_text(p_reason, 200, 'Reason', true);
    v_order public.orders%rowtype;
begin
    perform public.assert_authenticated(v_user_id);

    if char_length(v_reason) < 3 then
        raise exception 'Write a short reason for the cancellation.';
    end if;

    select o.* into v_order
    from public.orders o
    where o.id = v_order_id
      for update;

    if v_order.id is null or v_order.user_id <> v_user_id then
        raise exception 'Order not found.';
    end if;

    if v_order.status = 'CANCELLED' then
        raise exception 'This order is already cancelled.';
    end if;

    if v_order.status not in ('INQUIRY', 'QUOTED', 'ORDER_RECEIVED', 'PAYMENT_PENDING', 'PACKING') then
        raise exception 'This order can no longer be cancelled because it has been dispatched.';
    end if;

    if exists (
        select 1 from public.payments p
        where p.order_id = v_order_id
          and p.status in ('PAID', 'REFUND_PENDING')
    ) then
        raise exception 'This order is already paid. Ask the shop to refund it.';
    end if;

    -- Return reserved stock once. An inquiry or quotation reserved none, and a
    -- refund already did it when flagged.
    if v_order.status not in ('INQUIRY', 'QUOTED')
       and not exists (
        select 1 from public.payments p
        where p.order_id = v_order_id
          and p.stock_restored
    ) then
        update public.inventory i
           set stock_quantity = i.stock_quantity + oi.quantity,
               updated_at = v_now
          from public.order_items oi
         where oi.order_id = v_order_id
           and oi.product_id = i.product_id;
    end if;

    -- An unpaid payment claim from the customer is closed too.
    update public.payments p
       set status = 'FAILED',
           failure_reason = 'Order cancelled by the customer.',
           stock_restored = true,
           updated_at = v_now
     where p.order_id = v_order_id
       and p.status in ('PENDING', 'FAILED');

    update public.orders o
       set status = 'CANCELLED',
           cancel_reason = v_reason,
           cancelled_at = v_now,
           updated_at = v_now
     where o.id = v_order_id;
end;
$$;

-- The cart sends an inquiry first. It is the same as place_order but stock is
-- not reserved yet; the reservation happens in confirm_quotation.
drop function if exists public.place_inquiry(text, jsonb, text, text, numeric, text);

create or replace function public.place_inquiry(
    p_user_id text,
    p_items jsonb,
    p_delivery_zone text default '',
    p_delivery_address text default '',
    p_delivery_fee numeric default 0,
    p_idempotency_key text default ''
)
returns table (
    id text,
    order_number text,
    status text,
    total numeric
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := gen_random_uuid()::text;
    v_number text;
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_zone text := public.valid_text(p_delivery_zone, 40, 'Delivery zone');
    v_address text := public.valid_text(p_delivery_address, 300, 'Delivery address', true);
    v_fee numeric := round(public.valid_amount(p_delivery_fee, 'Delivery fee'), 2);
    v_key text := trim(coalesce(p_idempotency_key, ''));
    v_items_total numeric := 0;
    v_summary text := '';
    v_total numeric;
    v_existing public.orders%rowtype;
    v_item record;
begin
    perform public.assert_authenticated(v_user_id);

    if v_zone not in ('', 'InsideValley', 'OutsideValley') then
        raise exception 'Choose a delivery zone.';
    end if;

    if p_items is null
       or jsonb_typeof(p_items) <> 'array'
       or jsonb_array_length(p_items) = 0 then
        raise exception 'Your cart is empty.';
    end if;

    if jsonb_array_length(p_items) > 100 then
        raise exception 'Your cart has too many items.';
    end if;

    if exists (
        select 1 from jsonb_array_elements(p_items) e
        where jsonb_typeof(e) <> 'object'
           or jsonb_typeof(e -> 'product_id') <> 'string'
           or char_length(e ->> 'product_id') > 128
           or jsonb_typeof(e -> 'quantity') <> 'number'
           or (e ->> 'quantity') !~ '^[0-9]{1,7}$'
           or (e ->> 'quantity')::integer < 1
    ) then
        raise exception 'Invalid item in your cart.';
    end if;

    if exists (
        select 1 from jsonb_array_elements(p_items) e
        group by (e ->> 'product_id')
        having count(*) > 1
    ) then
        raise exception 'Each product may appear only once.';
    end if;

    if (
        select count(*) from public.products p
        where p.is_active
          and p.id in (select e ->> 'product_id' from jsonb_array_elements(p_items) e)
    ) <> jsonb_array_length(p_items) then
        raise exception 'One or more products are no longer available.';
    end if;

    if v_key <> '' then
        select o.* into v_existing
        from public.orders o
        where o.user_id = v_user_id
          and o.idempotency_key = v_key
        limit 1;
        if v_existing.id is not null then
            return query
            select v_existing.id, v_existing.order_number, v_existing.status, v_existing.total;
            return;
        end if;
    end if;

    v_number := 'INQ-' || to_char(timezone('Asia/Kathmandu', now()), 'YYYYMMDD') || '-' ||
                upper(substr(replace(v_id, '-', ''), 1, 6));

    insert into public.orders (
        id, order_number, user_id, status, total, summary,
        delivery_zone, delivery_address, delivery_fee,
        ordered_at, updated_at, idempotency_key
    )
    values (
        v_id, v_number, v_user_id, 'INQUIRY', 0, '',
        v_zone, v_address, v_fee, v_now, v_now, v_key
    );

    for v_item in
        select p.id, p.name, coalesce(pp.final_price, p.price) as price,
               (e ->> 'quantity')::integer as quantity
          from jsonb_array_elements(p_items) e
          join public.products p on p.id = e ->> 'product_id'
          left join lateral public.get_product_price(p.id) pp on true
         order by p.id
    loop
        insert into public.order_items (
            order_id, product_id, product_name, unit_price, quantity, line_total
        )
        values (
            v_id, v_item.id, v_item.name, v_item.price, v_item.quantity,
            round(v_item.price * v_item.quantity, 2)
        );
        v_items_total := v_items_total + round(v_item.price * v_item.quantity, 2);
        v_summary := v_summary || case when v_summary = '' then '' else ', ' end
            || v_item.quantity || ' × ' || v_item.name;
    end loop;

    v_total := round(v_items_total + v_fee, 2);

    update public.orders o
       set total = v_total,
           summary = v_summary
     where o.id = v_id;

    insert into public.notifications (user_id, title, body, kind, order_id)
    values (
        v_user_id,
        'Inquiry ' || v_number,
        'We received your inquiry. The shop will send you a quotation.',
        'ORDER',
        v_id
    );

    return query select v_id, v_number, 'INQUIRY'::text, v_total;
end;
$$;

-- The admin answers an inquiry with a quotation. Items may be removed, and
-- quantity and price may only go down. It can be sent again until the customer
-- orders.
drop function if exists public.send_quotation(text, text, jsonb);

create or replace function public.send_quotation(
    p_admin_id text,
    p_order_id text,
    p_items jsonb
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_order_id text := public.valid_id(p_order_id, 'order ID');
    v_status text;
    v_total numeric := 0;
    v_summary text := '';
begin
    perform public.assert_admin(p_admin_id);

    select o.status into v_status
      from public.orders o
     where o.id = v_order_id
       for update;

    if v_status is null then
        raise exception 'Order not found.';
    end if;

    if v_status not in ('INQUIRY', 'QUOTED') then
        raise exception 'A quotation can be sent only before the customer orders.';
    end if;

    if p_items is null
       or jsonb_typeof(p_items) <> 'array'
       or jsonb_array_length(p_items) = 0 then
        raise exception 'Keep at least one item in the quotation.';
    end if;

    if exists (
        select 1 from jsonb_array_elements(p_items) e
        where jsonb_typeof(e) <> 'object'
           or jsonb_typeof(e -> 'product_id') <> 'string'
           or jsonb_typeof(e -> 'quantity') <> 'number'
           or jsonb_typeof(e -> 'unit_price') <> 'number'
           or (e ->> 'quantity')::numeric < 1
           or (e ->> 'unit_price')::numeric < 0
    ) then
        raise exception 'Invalid quotation item.';
    end if;

    if exists (
        select 1
          from jsonb_array_elements(p_items) e
          left join public.order_items oi
            on oi.order_id = v_order_id
           and oi.product_id = e ->> 'product_id'
         where oi.product_id is null
            or (e ->> 'quantity')::integer > oi.quantity
            or (e ->> 'unit_price')::numeric > oi.unit_price
    ) then
        raise exception 'Items must be from the inquiry, and quantity and price may only go down.';
    end if;

    delete from public.order_items oi
     where oi.order_id = v_order_id
       and oi.product_id not in (
           select e ->> 'product_id' from jsonb_array_elements(p_items) e
       );

    update public.order_items oi
       set quantity = (e ->> 'quantity')::integer,
           unit_price = round((e ->> 'unit_price')::numeric, 2),
           line_total = round((e ->> 'unit_price')::numeric * (e ->> 'quantity')::integer, 2)
      from jsonb_array_elements(p_items) e
     where oi.order_id = v_order_id
       and oi.product_id = e ->> 'product_id';

    select coalesce(sum(oi.line_total), 0),
           coalesce(string_agg(oi.quantity || ' × ' || oi.product_name, ', ' order by oi.product_name), '')
      into v_total, v_summary
      from public.order_items oi
     where oi.order_id = v_order_id;

    update public.orders o
       set status = 'QUOTED',
           total = round(v_total + o.delivery_fee, 2),
           summary = v_summary,
           updated_at = v_now
     where o.id = v_order_id;
end;
$$;

-- The customer accepts the quotation and sends the order. The customer may
-- only remove items; prices and quantities stay as the shop quoted them.
-- Stock is reserved here, once.
drop function if exists public.confirm_quotation(text, text, jsonb);

create or replace function public.confirm_quotation(
    p_user_id text,
    p_order_id text,
    p_keep_product_ids jsonb
)
returns table (
    id text,
    order_number text,
    status text,
    total numeric
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_order_id text := public.valid_id(p_order_id, 'order ID');
    v_order public.orders%rowtype;
    v_item record;
    v_stock integer;
    v_total numeric := 0;
    v_summary text := '';
begin
    perform public.assert_authenticated(v_user_id);

    select o.* into v_order
      from public.orders o
     where o.id = v_order_id
       for update;

    if v_order.id is null or v_order.user_id <> v_user_id then
        raise exception 'Order not found.';
    end if;

    if v_order.status <> 'QUOTED' then
        raise exception 'There is no quotation to order yet.';
    end if;

    if p_keep_product_ids is null
       or jsonb_typeof(p_keep_product_ids) <> 'array'
       or jsonb_array_length(p_keep_product_ids) = 0 then
        raise exception 'Keep at least one item to send the order.';
    end if;

    if exists (
        select 1 from jsonb_array_elements_text(p_keep_product_ids) e
        where not exists (
            select 1 from public.order_items oi
            where oi.order_id = v_order_id and oi.product_id = e
        )
    ) then
        raise exception 'That item is not part of this quotation.';
    end if;

    delete from public.order_items oi
     where oi.order_id = v_order_id
       and oi.product_id not in (
           select jsonb_array_elements_text(p_keep_product_ids)
       );

    perform 1
      from public.inventory i
      join public.order_items oi on oi.product_id = i.product_id
     where oi.order_id = v_order_id
     order by i.product_id
       for update of i;

    for v_item in
        select oi.product_id, oi.product_name, oi.quantity, oi.line_total
          from public.order_items oi
         where oi.order_id = v_order_id
         order by oi.product_id
    loop
        select i.stock_quantity into v_stock
          from public.inventory i
         where i.product_id = v_item.product_id;

        if v_stock is null then
            raise exception 'Stock is not tracked for %.', v_item.product_name;
        end if;

        if v_stock < v_item.quantity then
            raise exception 'Only % left in stock for %.', v_stock, v_item.product_name;
        end if;

        update public.inventory i
           set stock_quantity = i.stock_quantity - v_item.quantity,
               updated_at = v_now
         where i.product_id = v_item.product_id;

        v_total := v_total + v_item.line_total;
        v_summary := v_summary || case when v_summary = '' then '' else ', ' end
            || v_item.quantity || ' × ' || v_item.product_name;
    end loop;

    update public.orders o
       set status = 'ORDER_RECEIVED',
           total = round(v_total + o.delivery_fee, 2),
           summary = v_summary,
           ordered_at = v_now,
           updated_at = v_now
     where o.id = v_order_id;

    return query
    select o.id, o.order_number, o.status, o.total
      from public.orders o
     where o.id = v_order_id;
end;
$$;

-- Line items of one order, for its owner or for an admin.
create or replace function public.list_order_items(
    p_user_id text,
    p_order_id text
)
returns table (
    product_id text,
    product_name text,
    unit_price numeric,
    quantity integer,
    line_total numeric
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_order_id text := public.valid_id(p_order_id, 'order ID');
begin
    perform public.assert_authenticated(v_user_id);
    if not exists (
        select 1 from public.orders o
        where o.id = v_order_id
          and (
              o.user_id = v_user_id
              or exists (
                  select 1 from public.users u
                  where u.id = v_user_id
                    and u.role = 'ADMIN'
                    and u.account_status = 'ACTIVE'
              )
          )
    ) then
        raise exception 'Order not found.';
    end if;

    return query
        select oi.product_id, oi.product_name, oi.unit_price,
               oi.quantity, oi.line_total
        from public.order_items oi
        where oi.order_id = v_order_id
        order by oi.product_name asc;
end;
$$;

create or replace function public.set_order_invoice(
    p_admin_id text,
    p_order_id text,
    p_invoice_url text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_order_id text := public.valid_id(p_order_id, 'order ID');
    v_url text := public.valid_url(p_invoice_url, 'invoice image');
begin
    perform public.assert_admin(p_admin_id);

    update public.orders
       set invoice_url = v_url,
           updated_at = (extract(epoch from now()) * 1000)::bigint
     where id = v_order_id;

    if not found then
        raise exception 'Order not found.';
    end if;
end;
$$;

create or replace function public.set_order_bilty(
    p_admin_id text,
    p_order_id text,
    p_bilty_url text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_order_id text := public.valid_id(p_order_id, 'order ID');
    v_url text := public.valid_url(p_bilty_url, 'bilty image');
begin
    perform public.assert_admin(p_admin_id);

    update public.orders
       set bilty_url = v_url,
           updated_at = (extract(epoch from now()) * 1000)::bigint
     where id = v_order_id;

    if not found then
        raise exception 'Order not found.';
    end if;
end;
$$;

grant execute on function public.list_my_orders(text, integer, integer) to anon, authenticated;
grant execute on function public.list_orders_for_admin(text, bigint, bigint, integer, integer) to anon, authenticated;
grant execute on function public.list_all_orders_for_admin(text, text, integer, integer) to anon, authenticated;
grant execute on function public.list_order_items(text, text) to anon, authenticated;
grant execute on function public.place_order(text, jsonb, text, text, numeric, text) to anon, authenticated;
grant execute on function public.place_inquiry(text, jsonb, text, text, numeric, text) to anon, authenticated;
grant execute on function public.send_quotation(text, text, jsonb) to anon, authenticated;
grant execute on function public.confirm_quotation(text, text, jsonb) to anon, authenticated;
grant execute on function public.advance_order_status(text, text, text) to anon, authenticated;
grant execute on function public.complete_order(text, text) to anon, authenticated;
grant execute on function public.cancel_order(text, text, text) to anon, authenticated;
grant execute on function public.set_order_invoice(text, text, text) to anon, authenticated;
grant execute on function public.set_order_bilty(text, text, text) to anon, authenticated;

-- The superseded RPCs would bypass the status machine and stock reservation.
drop function if exists public.update_order_status(text, text, text);
drop function if exists public.create_order(text, numeric, text, text);

-- 13. Delivery fees ------------------------------------------------------
--
-- Inside Kathmandu Valley the delivery fee is the Haversine distance from the
-- business headquarters to the customer's saved address, multiplied by the
-- per-km rate. Outside the valley the company does not collect the fee: the
-- customer pays the transport company directly, so the quoted fee is 0.
--
-- The valley outline is an approximate polygon (pairs of [latitude, longitude]);
-- edit `delivery_settings.valley_boundary` in SQL if the service area changes.

create table if not exists public.delivery_settings (
    setting_id text primary key default 'default',
    business_latitude double precision not null default 27.69017327651295,
    business_longitude double precision not null default 85.27912908697715,
    delivery_rate_per_km numeric(10, 2) not null default 50.00
        check (delivery_rate_per_km >= 0),
    minimum_delivery_fee numeric(10, 2) not null default 0.00
        check (minimum_delivery_fee >= 0),
    valley_boundary jsonb not null default '[
        [27.813, 85.245],
        [27.827, 85.330],
        [27.790, 85.380],
        [27.775, 85.430],
        [27.755, 85.470],
        [27.730, 85.530],
        [27.680, 85.560],
        [27.640, 85.560],
        [27.600, 85.540],
        [27.570, 85.480],
        [27.565, 85.400],
        [27.575, 85.330],
        [27.600, 85.270],
        [27.630, 85.225],
        [27.690, 85.195],
        [27.740, 85.195],
        [27.780, 85.215]
    ]'::jsonb,
    updated_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

alter table public.delivery_settings add column if not exists version integer not null default 1;

insert into public.delivery_settings (setting_id)
values ('default')
on conflict (setting_id) do nothing;

alter table public.delivery_settings enable row level security;
revoke all on table public.delivery_settings from anon, authenticated;

-- Great-circle distance in kilometres between two coordinates.
create or replace function public.haversine_km(
    p_lat1 double precision,
    p_lon1 double precision,
    p_lat2 double precision,
    p_lon2 double precision
)
returns double precision
language sql
immutable
parallel safe
as $$
    select 2 * 6371.0088 * asin(least(1.0, sqrt(
        power(sin(radians(p_lat2 - p_lat1) / 2), 2)
        + cos(radians(p_lat1)) * cos(radians(p_lat2))
          * power(sin(radians(p_lon2 - p_lon1) / 2), 2)
    )));
$$;

-- Ray-casting point-in-polygon test against the configured valley outline.
create or replace function public.is_inside_kathmandu_valley(
    p_latitude double precision,
    p_longitude double precision
)
returns boolean
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_points jsonb;
    v_count integer;
    v_inside boolean := false;
    v_i integer;
    v_j integer;
    v_lat_i double precision;
    v_lng_i double precision;
    v_lat_j double precision;
    v_lng_j double precision;
begin
    if p_latitude is null or p_longitude is null
       or (p_latitude = 0 and p_longitude = 0) then
        return false;
    end if;

    select ds.valley_boundary into v_points
      from public.delivery_settings ds
     where ds.setting_id = 'default';

    v_count := coalesce(jsonb_array_length(v_points), 0);
    if v_count < 3 then
        return false;
    end if;

    v_j := v_count - 1;
    for v_i in 0 .. v_count - 1 loop
        v_lat_i := (v_points -> v_i ->> 0)::double precision;
        v_lng_i := (v_points -> v_i ->> 1)::double precision;
        v_lat_j := (v_points -> v_j ->> 0)::double precision;
        v_lng_j := (v_points -> v_j ->> 1)::double precision;

        if ((v_lat_i > p_latitude) <> (v_lat_j > p_latitude))
           and (p_longitude < (v_lng_j - v_lng_i) * (p_latitude - v_lat_i)
                / nullif(v_lat_j - v_lat_i, 0) + v_lng_i) then
            v_inside := not v_inside;
        end if;

        v_j := v_i;
    end loop;

    return v_inside;
end;
$$;

-- Quote for an explicit delivery location.
--
-- p_outside_valley is the out-of-valley switch:
--   null  -> detect from the valley polygon
--   true  -> outside the valley (transport company collects its fee)
--   false -> inside the valley (compute the distance-based fee)
create or replace function public.quote_delivery(
    p_latitude double precision,
    p_longitude double precision,
    p_outside_valley boolean default null
)
returns table (
    inside_valley boolean,
    distance_km numeric,
    delivery_rate_per_km numeric,
    delivery_fee numeric,
    pay_to_transport_company boolean,
    message text
)
language plpgsql
volatile
security definer
set search_path = public, pg_temp
as $$
declare
    v_hq_lat double precision;
    v_hq_lng double precision;
    v_rate numeric;
    v_min_fee numeric;
    v_distance double precision;
    v_inside boolean;
    v_fee numeric;
begin
    perform public.enforce_rate_limit(
        'quote_delivery', public.request_client_ip(), 120, 60
    );

    if p_latitude is null or p_longitude is null
       or p_latitude < -90 or p_latitude > 90
       or p_longitude < -180 or p_longitude > 180
       or (p_latitude = 0 and p_longitude = 0) then
        raise exception 'Set a valid delivery location first.';
    end if;

    select ds.business_latitude, ds.business_longitude,
           ds.delivery_rate_per_km, ds.minimum_delivery_fee
      into v_hq_lat, v_hq_lng, v_rate, v_min_fee
      from public.delivery_settings ds
     where ds.setting_id = 'default';

    if not found then
        raise exception 'Delivery settings are not configured.';
    end if;

    v_distance := public.haversine_km(v_hq_lat, v_hq_lng, p_latitude, p_longitude);

    v_inside := case
        when p_outside_valley is null
            then public.is_inside_kathmandu_valley(p_latitude, p_longitude)
        else not p_outside_valley
    end;

    if v_inside then
        v_fee := round(greatest(v_min_fee, (v_distance * v_rate)::numeric), 2);
    else
        v_fee := 0;
    end if;

    return query
    select v_inside,
           round(v_distance::numeric, 2),
           v_rate,
           v_fee,
           not v_inside,
           case when v_inside
                then 'Delivery inside Kathmandu Valley.'
                else 'Outside Kathmandu Valley: the transportation fee is paid to the transport company.'
           end;
end;
$$;

-- Quote using the address saved on [p_user_id]'s profile.
create or replace function public.quote_delivery_for_user(
    p_user_id text,
    p_outside_valley boolean default null
)
returns table (
    inside_valley boolean,
    distance_km numeric,
    delivery_rate_per_km numeric,
    delivery_fee numeric,
    pay_to_transport_company boolean,
    message text
)
language plpgsql
volatile
security definer
set search_path = public, pg_temp
as $$
declare
    v_lat double precision;
    v_lng double precision;
    v_user_id text := public.valid_id(p_user_id, 'user ID');
begin
    perform public.assert_authenticated(v_user_id);
    select u.location_latitude, u.location_longitude
      into v_lat, v_lng
      from public.users u
     where u.id = v_user_id;

    if not found then
        raise exception 'Customer not found.';
    end if;

    if coalesce(v_lat, 0) = 0 and coalesce(v_lng, 0) = 0 then
        raise exception 'Add your delivery address first.';
    end if;

    return query select * from public.quote_delivery(v_lat, v_lng, p_outside_valley);
end;
$$;

grant execute on function public.haversine_km(double precision, double precision, double precision, double precision) to anon, authenticated;
grant execute on function public.is_inside_kathmandu_valley(double precision, double precision) to anon, authenticated;
grant execute on function public.quote_delivery(double precision, double precision, boolean) to anon, authenticated;
grant execute on function public.quote_delivery_for_user(text, boolean) to anon, authenticated;

-- Updates the single delivery settings row. Admin only. The valley boundary
-- is a JSON array of [latitude, longitude] points, at least three of them.
drop function if exists public.update_delivery_settings(text, numeric, numeric, double precision, double precision, jsonb);

create or replace function public.update_delivery_settings(
    p_admin_id text,
    p_delivery_rate_per_km numeric,
    p_minimum_delivery_fee numeric,
    p_business_latitude double precision,
    p_business_longitude double precision,
    p_valley_boundary jsonb,
    p_expected_version integer
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_rate numeric := public.valid_amount(p_delivery_rate_per_km, 'Delivery rate per km', 99999999.99);
    v_min_fee numeric := public.valid_amount(p_minimum_delivery_fee, 'Minimum delivery fee', 99999999.99);
    v_count integer;
    v_i integer;
    v_point jsonb;
    v_lat double precision;
    v_lng double precision;
    v_updated_at bigint := (extract(epoch from now()) * 1000)::bigint;
    v_version integer;
begin
    perform public.assert_admin(p_admin_id);

    if p_delivery_rate_per_km is null or p_minimum_delivery_fee is null then
        raise exception 'Delivery rate and minimum fee are required.';
    end if;

    if p_business_latitude is null or p_business_longitude is null
       or p_business_latitude::text in ('NaN', 'Infinity', '-Infinity')
       or p_business_longitude::text in ('NaN', 'Infinity', '-Infinity')
       or p_business_latitude < -90 or p_business_latitude > 90
       or p_business_longitude < -180 or p_business_longitude > 180
       or (p_business_latitude = 0 and p_business_longitude = 0) then
        raise exception 'Set a valid headquarters location.';
    end if;

    if p_valley_boundary is null or jsonb_typeof(p_valley_boundary) <> 'array'
       or jsonb_array_length(p_valley_boundary) < 3 then
        raise exception 'Valley boundary must be a list of at least 3 points.';
    end if;

    v_count := jsonb_array_length(p_valley_boundary);
    if v_count > 500 then
        raise exception 'Valley boundary has too many points (maximum 500).';
    end if;

    for v_i in 0 .. v_count - 1 loop
        v_point := p_valley_boundary -> v_i;
        if jsonb_typeof(v_point) <> 'array'
           or jsonb_array_length(v_point) <> 2
           or jsonb_typeof(v_point -> 0) <> 'number'
           or jsonb_typeof(v_point -> 1) <> 'number' then
            raise exception 'Each valley boundary point needs a latitude and a longitude.';
        end if;
        v_lat := (v_point ->> 0)::double precision;
        v_lng := (v_point ->> 1)::double precision;
        if v_lat < -90 or v_lat > 90 or v_lng < -180 or v_lng > 180 then
            raise exception 'Each valley boundary point needs a latitude and a longitude.';
        end if;
    end loop;

    select ds.version into v_version
      from public.delivery_settings ds
     where ds.setting_id = 'default'
       for update;

    if v_version is null then
        raise exception 'Delivery settings not found.';
    end if;

    if p_expected_version is null or v_version <> p_expected_version then
        raise exception 'Delivery settings were changed by another person. Reload and try again.';
    end if;

    update public.delivery_settings
       set delivery_rate_per_km = v_rate,
           minimum_delivery_fee = v_min_fee,
           business_latitude = p_business_latitude,
           business_longitude = p_business_longitude,
           valley_boundary = p_valley_boundary,
           updated_at = v_updated_at,
           version = version + 1
     where setting_id = 'default';

    if not found then
        insert into public.delivery_settings (
            setting_id, delivery_rate_per_km, minimum_delivery_fee,
            business_latitude, business_longitude, valley_boundary, updated_at
        )
        values (
            'default', v_rate, v_min_fee,
            p_business_latitude, p_business_longitude, p_valley_boundary, v_updated_at
        );
    end if;
end;
$$;

grant execute on function public.update_delivery_settings(text, numeric, numeric, double precision, double precision, jsonb, integer) to anon, authenticated;

-- Admin-only read of the delivery settings, used by the admin settings screen.
drop function if exists public.get_delivery_settings(text);
create or replace function public.get_delivery_settings(p_admin_id text)
returns table (
    delivery_rate_per_km numeric,
    minimum_delivery_fee numeric,
    business_latitude double precision,
    business_longitude double precision,
    valley_boundary jsonb,
    version integer
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_admin(p_admin_id);

    return query
    select ds.delivery_rate_per_km,
           ds.minimum_delivery_fee,
           ds.business_latitude,
           ds.business_longitude,
           ds.valley_boundary,
           ds.version
      from public.delivery_settings ds
     where ds.setting_id = 'default';

    if not found then
        return query
        select 50::numeric,
               0::numeric,
               27.69017327651295::double precision,
               85.27912908697715::double precision,
               '[]'::jsonb,
               1::integer;
    end if;
end;
$$;

grant execute on function public.get_delivery_settings(text) to anon, authenticated;

-- 14. Deals and promotional banners ---------------------------------------
--
-- A deal discounts a set of products (scope PRODUCT) or every product in a
-- set of categories (scope CATEGORY). The discount is a percent (0-100) or a
-- flat rupee amount, and it runs between starts_at and ends_at (epoch ms).
-- Each banner can point to one deal; tapping the banner shows the deal items.
-- Only rows with is_active = true are read by customers. Admins manage every
-- row through the checked RPCs below. Banner images live in the public
-- `banners` bucket.

create table if not exists public.deals (
    id text primary key default gen_random_uuid()::text,
    title text not null default '',
    scope text not null default 'PRODUCT' check (scope in ('PRODUCT', 'CATEGORY')),
    discount_type text not null default 'PERCENT' check (discount_type in ('PERCENT', 'FLAT')),
    discount_value numeric not null default 0,
    starts_at bigint not null default 0,
    ends_at bigint not null default 0,
    is_active boolean not null default true,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists deals_active_idx
    on public.deals (is_active, starts_at, ends_at);

alter table public.deals enable row level security;
revoke all on table public.deals from anon, authenticated;

create table if not exists public.deal_products (
    deal_id text not null references public.deals (id) on delete cascade,
    product_id text not null references public.products (id) on delete cascade,
    primary key (deal_id, product_id)
);

create index if not exists deal_products_product_idx on public.deal_products (product_id);

alter table public.deal_products enable row level security;
revoke all on table public.deal_products from anon, authenticated;

create table if not exists public.deal_categories (
    deal_id text not null references public.deals (id) on delete cascade,
    category_id text not null references public.categories (id) on delete cascade,
    primary key (deal_id, category_id)
);

create index if not exists deal_categories_category_idx on public.deal_categories (category_id);

alter table public.deal_categories enable row level security;
revoke all on table public.deal_categories from anon, authenticated;

-- Deals that are switched on and running right now. The view is owned by the
-- table owner, so it can read the revoked `deals` table; only the running
-- rows are exposed.
create or replace view public.active_deals as
select d.id, d.title, d.scope, d.discount_type, d.discount_value,
       d.starts_at, d.ends_at, d.is_active, d.created_at
from public.deals d
where d.is_active
  and d.starts_at <= (extract(epoch from now()) * 1000)::bigint
  and d.ends_at >= (extract(epoch from now()) * 1000)::bigint;

grant select on table public.active_deals to anon, authenticated;

create or replace function public.list_active_deals()
returns table (
    id text,
    title text,
    scope text,
    discount_type text,
    discount_value numeric,
    starts_at bigint,
    ends_at bigint,
    is_active boolean,
    created_at bigint
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select d.id, d.title, d.scope, d.discount_type, d.discount_value,
           d.starts_at, d.ends_at, d.is_active, d.created_at
    from public.active_deals d
    order by d.created_at desc;
$$;

-- Price of one product after the best running deal is applied. The best deal
-- is the one that gives the lowest final price. When no deal covers the
-- product, the final price equals the base price and the deal fields are
-- blank.
create or replace function public.get_product_price(p_product_id text)
returns table (
    product_id text,
    base_price numeric,
    final_price numeric,
    deal_id text,
    deal_title text,
    discount_type text,
    discount_value numeric
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select p.id,
           p.price,
           coalesce(b.best_price, p.price),
           coalesce(b.deal_id, ''),
           coalesce(b.deal_title, ''),
           coalesce(b.discount_type, ''),
           coalesce(b.discount_value, 0)
    from public.products p
    left join lateral (
        select d.id as deal_id,
               d.title as deal_title,
               d.discount_type,
               d.discount_value,
               greatest(
                   0,
                   round(
                       case
                           when d.discount_type = 'PERCENT'
                               then p.price * (1 - d.discount_value / 100)
                           else p.price - d.discount_value
                       end,
                       2
                   )
               ) as best_price
        from public.active_deals d
        where (d.scope = 'PRODUCT' and exists (
                   select 1 from public.deal_products dp
                   where dp.deal_id = d.id and dp.product_id = p.id
               ))
           or (d.scope = 'CATEGORY' and exists (
                   select 1 from public.deal_categories dc
                   where dc.deal_id = d.id and dc.category_id = p.category_id
               ))
        order by best_price asc, d.created_at desc
        limit 1
    ) b on true
    where p.id = p_product_id;
$$;

create or replace function public.get_deal(p_deal_id text)
returns table (
    id text,
    title text,
    scope text,
    discount_type text,
    discount_value numeric,
    starts_at bigint,
    ends_at bigint,
    is_active boolean,
    created_at bigint
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select d.id, d.title, d.scope, d.discount_type, d.discount_value,
           d.starts_at, d.ends_at, d.is_active, d.created_at
    from public.deals d
    where d.id = p_deal_id;
$$;

create or replace function public.list_all_deals(p_admin_id text)
returns table (
    id text,
    title text,
    scope text,
    discount_type text,
    discount_value numeric,
    starts_at bigint,
    ends_at bigint,
    is_active boolean,
    created_at bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_admin(p_admin_id);

    return query
        select d.id, d.title, d.scope, d.discount_type, d.discount_value,
               d.starts_at, d.ends_at, d.is_active, d.created_at
        from public.deals d
        order by d.created_at desc;
end;
$$;

-- Products that belong to a deal. Same shape as list_products so the client
-- can reuse the Product model.
create or replace function public.list_deal_products(p_deal_id text)
returns table (
    id text,
    name text,
    description text,
    brand_id text,
    brand_name text,
    category_id text,
    category_name text,
    grade_id text,
    grade_name text,
    price numeric,
    image_url text,
    is_active boolean,
    stock_quantity integer
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select p.id, p.name, p.description,
           coalesce(p.brand_id, ''), coalesce(b.name, ''),
           coalesce(p.category_id, ''), coalesce(c.name, ''),
           coalesce(p.grade_id, ''), coalesce(g.name, ''),
           p.price, p.image_url, p.is_active,
           coalesce(i.stock_quantity, 0)
    from public.deals d
    join public.products p
      on p.is_active
     and (
           (d.scope = 'PRODUCT' and exists (
               select 1 from public.deal_products dp
               where dp.deal_id = d.id and dp.product_id = p.id
           ))
        or (d.scope = 'CATEGORY' and exists (
               select 1 from public.deal_categories dc
               where dc.deal_id = d.id and dc.category_id = p.category_id
           ))
     )
    left join public.brands b on b.id = p.brand_id
    left join public.categories c on c.id = p.category_id
    left join public.grades g on g.id = p.grade_id
    left join public.inventory i on i.product_id = p.id
    where d.id = p_deal_id
    order by lower(p.name);
$$;

create or replace function public.create_deal(
    p_admin_id text,
    p_title text,
    p_scope text,
    p_discount_type text,
    p_discount_value numeric,
    p_starts_at bigint,
    p_ends_at bigint,
    p_product_ids text[] default array[]::text[],
    p_category_ids text[] default array[]::text[]
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_title text := public.valid_text(p_title, 120, 'Deal title');
    v_scope text := upper(trim(coalesce(p_scope, '')));
    v_type text := upper(trim(coalesce(p_discount_type, '')));
    v_value numeric := coalesce(p_discount_value, 0);
    v_starts bigint := coalesce(p_starts_at, 0);
    v_ends bigint := coalesce(p_ends_at, 0);
    v_deal_id text;
    v_id text;
begin
    perform public.assert_admin(p_admin_id);

    if v_title = '' then
        raise exception 'Enter a deal title.';
    end if;

    if v_scope not in ('PRODUCT', 'CATEGORY') then
        raise exception 'Deal scope must be PRODUCT or CATEGORY.';
    end if;

    if v_type not in ('PERCENT', 'FLAT') then
        raise exception 'Discount type must be PERCENT or FLAT.';
    end if;

    if v_value <= 0 or v_value::text in ('NaN', 'Infinity', '-Infinity')
       or v_value > 9999999999.99 then
        raise exception 'Discount value must be greater than zero.';
    end if;

    if v_type = 'PERCENT' and v_value > 100 then
        raise exception 'Percent discount cannot be more than 100.';
    end if;

    if v_starts <= 0 or v_ends <= 0
       or v_starts > 9999999999999 or v_ends > 9999999999999 then
        raise exception 'Choose a start date and an end date for the deal.';
    end if;

    if v_ends <= v_starts then
        raise exception 'The end date must be after the start date.';
    end if;

    if v_scope = 'PRODUCT' then
        if p_product_ids is null or coalesce(array_length(p_product_ids, 1), 0) = 0 then
            raise exception 'Choose at least one product for the deal.';
        end if;
        if array_length(p_product_ids, 1) > 100 then
            raise exception 'A deal can include at most 100 products.';
        end if;
        foreach v_id in array p_product_ids loop
            v_id := public.valid_optional_id(v_id, 'product ID');
            if v_id is null then
                raise exception 'Invalid product ID.';
            end if;
            if not exists (select 1 from public.products p where p.id = v_id) then
                raise exception 'Product not found.';
            end if;
        end loop;
    else
        if p_category_ids is null or coalesce(array_length(p_category_ids, 1), 0) = 0 then
            raise exception 'Choose at least one category for the deal.';
        end if;
        if array_length(p_category_ids, 1) > 100 then
            raise exception 'A deal can include at most 100 categories.';
        end if;
        foreach v_id in array p_category_ids loop
            v_id := public.valid_optional_id(v_id, 'category ID');
            if v_id is null then
                raise exception 'Invalid category ID.';
            end if;
            if not exists (select 1 from public.categories c where c.id = v_id) then
                raise exception 'Category not found.';
            end if;
        end loop;
    end if;

    insert into public.deals (
        title, scope, discount_type, discount_value, starts_at, ends_at
    )
    values (
        v_title, v_scope, v_type, v_value, v_starts, v_ends
    )
    returning id into v_deal_id;

    if v_scope = 'PRODUCT' then
        insert into public.deal_products (deal_id, product_id)
        select distinct v_deal_id, trim(pid)
        from unnest(p_product_ids) as pid
        on conflict do nothing;
    else
        insert into public.deal_categories (deal_id, category_id)
        select distinct v_deal_id, trim(cid)
        from unnest(p_category_ids) as cid
        on conflict do nothing;
    end if;
end;
$$;

create or replace function public.set_deal_active(
    p_admin_id text,
    p_id text,
    p_is_active boolean
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := public.valid_id(p_id, 'deal ID');
begin
    perform public.assert_admin(p_admin_id);

    update public.deals
       set is_active = coalesce(p_is_active, false)
     where id = v_id;

    if not found then
        raise exception 'Deal not found.';
    end if;
end;
$$;

create or replace function public.delete_deal(
    p_admin_id text,
    p_id text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := public.valid_id(p_id, 'deal ID');
begin
    perform public.assert_admin(p_admin_id);

    -- Banners keep working after their deal is gone, just without a link.
    update public.promotional_banners
       set deal_id = ''
     where deal_id = v_id;

    delete from public.deals where id = v_id;

    if not found then
        raise exception 'Deal not found.';
    end if;
end;
$$;

create table if not exists public.promotional_banners (
    id text primary key default gen_random_uuid()::text,
    title text not null default '',
    subtitle text not null default '',
    image_url text not null default '',
    deal_id text not null default '',
    is_active boolean not null default true,
    sort_order integer not null default 0,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

-- The table may already exist from an earlier run, so add deal_id here too.
alter table public.promotional_banners add column if not exists deal_id text not null default '';

create index if not exists promotional_banners_active_idx
    on public.promotional_banners (is_active, sort_order, created_at desc);

alter table public.promotional_banners enable row level security;
revoke all on table public.promotional_banners from anon, authenticated;

-- Return shapes gained deal_id, so drop the old signatures before recreating.
drop function if exists public.list_active_banners();
drop function if exists public.list_all_banners(text);
drop function if exists public.create_banner(text, text, text, text, integer, boolean);
drop function if exists public.create_banner(text, text, text, text, integer, boolean, text);

create function public.list_active_banners()
returns table (
    id text,
    title text,
    subtitle text,
    image_url text,
    deal_id text,
    sort_order integer
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select b.id, b.title, b.subtitle, b.image_url, b.deal_id, b.sort_order
    from public.promotional_banners b
    where b.is_active
    order by b.sort_order asc, b.created_at desc;
$$;

create function public.list_all_banners(p_admin_id text)
returns table (
    id text,
    title text,
    subtitle text,
    image_url text,
    deal_id text,
    is_active boolean,
    sort_order integer,
    created_at bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_admin(p_admin_id);

    return query
        select b.id, b.title, b.subtitle, b.image_url, b.deal_id,
               b.is_active, b.sort_order, b.created_at
        from public.promotional_banners b
        order by b.sort_order asc, b.created_at desc;
end;
$$;

create function public.create_banner(
    p_admin_id text,
    p_title text,
    p_subtitle text,
    p_image_url text,
    p_sort_order integer default 0,
    p_is_active boolean default true,
    p_deal_id text default ''
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_title text := public.valid_text(p_title, 120, 'Banner title');
    v_subtitle text := public.valid_text(p_subtitle, 200, 'Banner subtitle');
    v_image_url text := public.valid_url(p_image_url, 'banner image');
    v_deal_id text := coalesce(public.valid_optional_id(p_deal_id, 'deal ID'), '');
    v_sort_order integer := coalesce(p_sort_order, 0);
begin
    perform public.assert_admin(p_admin_id);

    if v_image_url = '' then
        raise exception 'Add a banner image.';
    end if;

    if v_sort_order < -10000 or v_sort_order > 10000 then
        raise exception 'Sort order must be between -10000 and 10000.';
    end if;

    if v_deal_id <> '' and not exists (select 1 from public.deals d where d.id = v_deal_id) then
        raise exception 'Deal not found.';
    end if;

    insert into public.promotional_banners (
        title, subtitle, image_url, deal_id, is_active, sort_order
    )
    values (
        v_title,
        v_subtitle,
        v_image_url,
        v_deal_id,
        coalesce(p_is_active, true),
        v_sort_order
    );
end;
$$;

create or replace function public.set_banner_deal(
    p_admin_id text,
    p_id text,
    p_deal_id text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_deal_id text := coalesce(public.valid_optional_id(p_deal_id, 'deal ID'), '');
    v_id text := public.valid_id(p_id, 'banner ID');
begin
    perform public.assert_admin(p_admin_id);

    if v_deal_id <> '' and not exists (select 1 from public.deals d where d.id = v_deal_id) then
        raise exception 'Deal not found.';
    end if;

    update public.promotional_banners
       set deal_id = v_deal_id
     where id = v_id;

    if not found then
        raise exception 'Banner not found.';
    end if;
end;
$$;

create or replace function public.set_banner_active(
    p_admin_id text,
    p_id text,
    p_is_active boolean
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := public.valid_id(p_id, 'banner ID');
begin
    perform public.assert_admin(p_admin_id);

    update public.promotional_banners
       set is_active = coalesce(p_is_active, false)
     where id = v_id;

    if not found then
        raise exception 'Banner not found.';
    end if;
end;
$$;

create or replace function public.delete_banner(
    p_admin_id text,
    p_id text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := public.valid_id(p_id, 'banner ID');
begin
    perform public.assert_admin(p_admin_id);

    delete from public.promotional_banners where id = v_id;

    if not found then
        raise exception 'Banner not found.';
    end if;
end;
$$;

insert into storage.buckets (id, name, public)
values ('banners', 'banners', false)
on conflict (id) do update set public = false;

-- Server-side upload limits. The app checks size and type before an upload;
-- these limits also stop a client that skips the app (5 MB, image formats).
update storage.buckets
   set file_size_limit = 5242880,
       allowed_mime_types = array['image/jpeg', 'image/png', 'image/webp', 'image/gif']
 where id in ('profile_pictures', 'product_images', 'invoices', 'banners');

drop policy if exists "Banner images are publicly readable" on storage.objects;
drop policy if exists "Banner images are readable" on storage.objects;
drop policy if exists "Banner images can be uploaded" on storage.objects;
drop policy if exists "Banner images can be replaced" on storage.objects;
drop policy if exists "Banner images can be deleted" on storage.objects;
create policy "Banner images are readable"
    on storage.objects for select
    to anon, authenticated
    using (bucket_id = 'banners'
           and public.storage_can_read(bucket_id, name));
create policy "Banner images can be uploaded"
    on storage.objects for insert
    to anon, authenticated
    with check (bucket_id = 'banners'
                and public.storage_can_write(bucket_id, name));
create policy "Banner images can be replaced"
    on storage.objects for update
    to anon, authenticated
    using (bucket_id = 'banners'
           and public.storage_can_write(bucket_id, name))
    with check (bucket_id = 'banners'
                and public.storage_can_write(bucket_id, name));
create policy "Banner images can be deleted"
    on storage.objects for delete
    to anon, authenticated
    using (bucket_id = 'banners'
           and public.storage_can_write(bucket_id, name));


grant execute on function public.list_active_deals() to anon, authenticated;
grant execute on function public.get_product_price(text) to anon, authenticated;
grant execute on function public.get_deal(text) to anon, authenticated;
grant execute on function public.list_all_deals(text) to anon, authenticated;
grant execute on function public.list_deal_products(text) to anon, authenticated;
grant execute on function public.create_deal(text, text, text, text, numeric, bigint, bigint, text[], text[]) to anon, authenticated;
grant execute on function public.set_deal_active(text, text, boolean) to anon, authenticated;
grant execute on function public.delete_deal(text, text) to anon, authenticated;
grant execute on function public.list_active_banners() to anon, authenticated;
grant execute on function public.list_all_banners(text) to anon, authenticated;
grant execute on function public.create_banner(text, text, text, text, integer, boolean, text) to anon, authenticated;
grant execute on function public.set_banner_deal(text, text, text) to anon, authenticated;
grant execute on function public.set_banner_active(text, text, boolean) to anon, authenticated;
grant execute on function public.delete_banner(text, text) to anon, authenticated;

-- 15. Password resets ---------------------------------------------------
--
-- There is no SMS/OTP provider, so an admin generates a 6-digit code in the
-- admin panel and reads it to the customer over the phone. Only a bcrypt hash
-- of the code is stored, it expires after 15 minutes, and it can be used once.

create table if not exists public.password_resets (
    id text primary key default gen_random_uuid()::text,
    user_id text not null references public.users (id) on delete cascade,
    code_hash text not null,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
    expires_at bigint not null,
    used_at bigint
);

create index if not exists password_resets_user_id_idx on public.password_resets (user_id);

alter table public.password_resets enable row level security;
revoke all on table public.password_resets from anon, authenticated;

-- Admin side: stores the code the admin generated in the app.
drop function if exists public.create_password_reset(text, text, text);

create or replace function public.create_password_reset(
    p_admin_id text,
    p_phone text,
    p_code text
)
returns table (phone_number text, expires_at bigint)
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_phone text := trim(coalesce(p_phone, ''));
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text;
    v_expires bigint := v_now + 15 * 60 * 1000;
    v_code text := trim(coalesce(p_code, ''));
begin
    perform public.assert_authenticated(p_admin_id);

    if not exists (
        select 1 from public.users u
        where u.id = p_admin_id and u.role = 'ADMIN' and u.account_status = 'ACTIVE'
    ) then
        raise exception 'Only an admin can start a password reset.';
    end if;

    perform public.enforce_rate_limit('create_password_reset', p_admin_id, 20, 600);

    v_phone := public.valid_phone(p_phone);

    if v_code !~ '^[0-9]{6}$' then
        raise exception 'Reset code must be exactly 6 digits.';
    end if;

    select u.id into v_user_id
    from public.users u
    where public.normalize_phone(u.phone_number) = v_phone;
    if v_user_id is null then
        raise exception 'Could not create a reset code for this phone number.';
    end if;

    -- A new code replaces any earlier unused one for this account.
    update public.password_resets r
    set used_at = v_now
    where r.user_id = v_user_id and r.used_at is null;

    insert into public.password_resets (user_id, code_hash, created_at, expires_at)
    values (v_user_id, crypt(v_code, gen_salt('bf')), v_now, v_expires);

    return query select v_phone, v_expires;
end;
$$;

-- Customer side: checks the code and sets the new password.
drop function if exists public.reset_password_with_code(text, text, text);

create or replace function public.reset_password_with_code(
    p_phone text,
    p_code text,
    p_new_password text
)
returns table (error_message text)
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_phone text := trim(coalesce(p_phone, ''));
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text;
    v_reset_id text;
    v_code text := trim(coalesce(p_code, ''));
    v_new_password text;
begin
    perform public.enforce_rate_limit(
        'reset_password:ip', public.request_client_ip(), 30, 900
    );
    perform public.enforce_rate_limit(
        'reset_password:phone',
        public.request_client_ip() || '|' || left(v_phone, 64),
        10,
        900
    );

    v_phone := public.valid_phone(p_phone);
    if v_code !~ '^[0-9]{6}$' then
        raise exception 'Reset code must be exactly 6 digits.';
    end if;
    v_new_password := public.valid_password(p_new_password, 8);

    select u.id into v_user_id
    from public.users u
    where public.normalize_phone(u.phone_number) = v_phone;
    if v_user_id is null then
        -- Same reply as a wrong code: do not reveal whether this phone has an
        -- account. Return instead of raising, so the attempt stays counted in
        -- the rate limit table. A raised error rolls the count back.
        return query select 'That reset code is invalid or has expired. Ask Shubham Power for a new code.'::text;
        return;
    end if;

    select r.id into v_reset_id
    from public.password_resets r
    where r.user_id = v_user_id
      and r.used_at is null
      and r.expires_at > v_now
      and r.code_hash = crypt(v_code, r.code_hash)
    order by r.created_at desc
    limit 1;

    if v_reset_id is null then
        return query select 'That reset code is invalid or has expired. Ask Shubham Power for a new code.'::text;
        return;
    end if;

    -- Claim the code atomically so two simultaneous submits cannot both use it.
    update public.password_resets r
    set used_at = v_now
    where r.id = v_reset_id and r.used_at is null;

    if not found then
        return query select 'That reset code is invalid or has expired. Ask Shubham Power for a new code.'::text;
        return;
    end if;

    -- Any other live code for this account stops working too, so one reset
    -- cannot be followed by a second one with an older code.
    update public.password_resets r
    set used_at = v_now
    where r.user_id = v_user_id and r.used_at is null;

    update public.users u
    set password_hash = crypt(v_new_password, gen_salt('bf'))
    where u.id = v_user_id;

    -- A password reset ends every signed-in session for this account, so an
    -- old device cannot keep using tokens issued with the old password.
    update public.user_sessions s
    set revoked_at = v_now
    where s.user_id = v_user_id
      and s.revoked_at is null;

    return query select ''::text;
end;
$$;

grant execute on function public.create_password_reset(text, text, text) to anon, authenticated;
grant execute on function public.reset_password_with_code(text, text, text) to anon, authenticated;

-- 16. Session tokens -----------------------------------------------------
--
-- Login issues an opaque access token (1 hour) and a refresh token (30 days).
-- Only their sha256 hashes are stored, so the table cannot be replayed if it
-- leaks. `resume_session` runs on every launch: it accepts a live access token
-- and mints a new one from the refresh token once the old one has expired.

create table if not exists public.user_sessions (
    id text primary key default gen_random_uuid()::text,
    user_id text not null references public.users (id) on delete cascade,
    access_token_hash text not null,
    refresh_token_hash text not null,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
    access_expires_at bigint not null,
    refresh_expires_at bigint not null,
    last_refreshed_at bigint,
    revoked_at bigint
);

create index if not exists user_sessions_user_id_idx on public.user_sessions (user_id);
-- Every authenticated RPC looks up the session by access token hash. Without
-- this index that lookup scans the whole session table on each request.
create index if not exists user_sessions_access_idx
    on public.user_sessions (access_token_hash);
create unique index if not exists user_sessions_refresh_key on public.user_sessions (refresh_token_hash);

alter table public.user_sessions enable row level security;
revoke all on table public.user_sessions from anon, authenticated;

-- Removing or suspending an account cuts its access at once. The guards above
-- already reject tokens of a non-ACTIVE account, and deleting the user cascades
-- to this table. This trigger also marks every live session revoked, so the
-- refresh token dies and an old session cannot return if the account is made
-- ACTIVE again later.
create or replace function public.revoke_sessions_on_account_change()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    update public.user_sessions s
    set revoked_at = v_now
    where s.user_id = new.id
      and s.revoked_at is null;
    return new;
end;
$$;

revoke all on function public.revoke_sessions_on_account_change() from public, anon, authenticated;

drop trigger if exists users_deactivate_revokes_sessions on public.users;
create trigger users_deactivate_revokes_sessions
after update of account_status on public.users
for each row
when (new.account_status is distinct from 'ACTIVE')
execute function public.revoke_sessions_on_account_change();

-- Login: verifies the password and starts a new session.
drop function if exists public.issue_session(text, text);

create or replace function public.issue_session(
    p_phone text,
    p_password text
)
returns table (
    user_id text,
    phone_number text,
    role text,
    access_token text,
    refresh_token text,
    access_expires_at bigint,
    refresh_expires_at bigint,
    error_message text
)
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_ip text := public.request_client_ip();
    v_user public.users%rowtype;
    v_access text := encode(gen_random_bytes(32), 'hex');
    v_refresh text := encode(gen_random_bytes(32), 'hex');
    v_phone text;
    v_password text;
    v_hash text;
    v_computed text;
begin
    v_phone := public.valid_phone(p_phone);
    v_password := public.valid_password(p_password, 1);

    perform public.enforce_rate_limit('issue_session:ip', v_ip, 60, 300);
    perform public.enforce_rate_limit(
        'issue_session:phone',
        v_ip || '|' || left(v_phone, 64),
        10,
        300
    );
    perform public.enforce_rate_limit(
        'login:account', left(v_phone, 64), 20, 900
    );

    if public.login_is_locked(v_phone, v_ip) then
        raise exception 'Too many failed sign-in attempts. Please wait 15 minutes and try again.';
    end if;

    select * into v_user
    from public.users u
    where public.normalize_phone(u.phone_number) = v_phone
    limit 1;

    -- Run bcrypt even when the phone number is unknown, so response time
    -- does not reveal which accounts exist.
    v_hash := case
        when v_user.id is not null and v_user.password_hash <> ''
            then v_user.password_hash
        else '$2a$06$' || repeat('a', 53)
    end;
    v_computed := crypt(v_password, v_hash);

    if v_user.id is null
       or v_user.password_hash = ''
       or v_computed <> v_hash then
        perform public.login_record_failure(v_phone, v_ip);
        -- Return the error as data instead of raising it, so the failed
        -- attempt stays counted in the rate limit table.
        return query select
            ''::text, ''::text, ''::text, ''::text, ''::text,
            0::bigint, 0::bigint,
            'Incorrect phone number or password.'::text;
        return;
    end if;

    perform public.login_clear_failures(v_phone);

    if coalesce(v_user.account_status, 'ACTIVE') <> 'ACTIVE' then
        return query select
            ''::text, ''::text, ''::text, ''::text, ''::text,
            0::bigint, 0::bigint,
            'This account is not active. Contact Shubham Power.'::text;
        return;
    end if;

    insert into public.user_sessions (
        user_id, access_token_hash, refresh_token_hash, created_at,
        access_expires_at, refresh_expires_at
    ) values (
        v_user.id,
        encode(digest(v_access, 'sha256'), 'hex'),
        encode(digest(v_refresh, 'sha256'), 'hex'),
        v_now,
        v_now + 60::bigint * 60 * 1000,
        v_now + 30::bigint * 24 * 60 * 60 * 1000
    );

    return query select
        v_user.id,
        v_user.phone_number,
        v_user.role,
        v_access,
        v_refresh,
        v_now + 60::bigint * 60 * 1000,
        v_now + 30::bigint * 24 * 60 * 60 * 1000,
        ''::text;
end;
$$;

-- Launch: validates the stored pair and refreshes an expired access token.
drop function if exists public.resume_session(text, text);

create or replace function public.resume_session(
    p_access_token text,
    p_refresh_token text
)
returns table (
    user_id text,
    phone_number text,
    role text,
    access_token text,
    access_expires_at bigint,
    refresh_expires_at bigint
)
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_session public.user_sessions%rowtype;
    v_user public.users%rowtype;
    v_new_access text := encode(gen_random_bytes(32), 'hex');
    v_access text;
    v_access_hash text;
    v_access_expires bigint;
    v_raw_access text := public.valid_text(p_access_token, 128, 'access token');
    v_raw_refresh text := public.valid_text(p_refresh_token, 128, 'refresh token');
begin
    perform public.enforce_rate_limit(
        'resume_session', public.request_client_ip(), 120, 300
    );

    v_access := nullif(v_raw_access, '');
    v_access_hash := encode(digest(v_raw_access, 'sha256'), 'hex');

    select * into v_session
    from public.user_sessions s
    where s.revoked_at is null
      and (
        (v_raw_access <> ''
            and s.access_token_hash = encode(digest(v_raw_access, 'sha256'), 'hex')
            and s.access_expires_at > v_now)
        or
        (v_raw_refresh <> ''
            and s.refresh_token_hash = encode(digest(v_raw_refresh, 'sha256'), 'hex')
            and s.refresh_expires_at > v_now)
      )
    limit 1;

    if v_session.id is null then
        raise exception 'Your session has expired. Please log in again.';
    end if;

    select * into v_user from public.users u where u.id = v_session.user_id;
    if v_user.id is null or coalesce(v_user.account_status, 'ACTIVE') <> 'ACTIVE' then
        update public.user_sessions s set revoked_at = v_now where s.id = v_session.id;
        raise exception 'Your session has expired. Please log in again.';
    end if;

    v_access_expires := v_session.access_expires_at;

    -- The access token ran out (the row was matched through the refresh token),
    -- or the caller sent a different one, so mint a new one and keep the same
    -- refresh window.
    if v_session.access_expires_at <= v_now or v_session.access_token_hash <> v_access_hash then
        v_access := v_new_access;
        v_access_expires := v_now + 60::bigint * 60 * 1000;
        update public.user_sessions s
        set access_token_hash = encode(digest(v_new_access, 'sha256'), 'hex'),
            access_expires_at = v_access_expires,
            last_refreshed_at = v_now
        where s.id = v_session.id;
    end if;

    return query select
        v_user.id,
        v_user.phone_number,
        v_user.role,
        v_access,
        v_access_expires,
        v_session.refresh_expires_at;
end;
$$;

-- Logout: the session stops working immediately. The client sends its
-- refresh token, and may also send its live access token in the request
-- header, so either secret can revoke the session.
drop function if exists public.revoke_session(text);

create or replace function public.revoke_session(p_refresh_token text)
returns void
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_refresh text := public.valid_text(p_refresh_token, 128, 'refresh token');
    v_access text := public.request_access_token();
begin
    perform public.enforce_rate_limit(
        'revoke_session', public.request_client_ip(), 60, 300
    );

    update public.user_sessions s
    set revoked_at = v_now
    where s.revoked_at is null
      and (
        s.refresh_token_hash = encode(digest(v_refresh, 'sha256'), 'hex')
        or (
          v_access <> ''
          and s.access_token_hash = encode(digest(v_access, 'sha256'), 'hex')
        )
      );
end;
$$;

grant execute on function public.issue_session(text, text) to anon, authenticated;
grant execute on function public.resume_session(text, text) to anon, authenticated;
grant execute on function public.revoke_session(text) to anon, authenticated;

-- 17. Company blacklist --------------------------------------------------
--
-- A company that does not pay tax (or breaks another rule) is blacklisted with
-- a written reason. The app matches on the trimmed, lowercased company name, so
-- every account of that company is affected: signing in shows the reason
-- instead of the home screen. Renaming the company in the profile does not lift
-- the blacklist; only an admin can remove it here.

create table if not exists public.company_blacklist (
    company_key text primary key,
    company_name text not null default '',
    reason text not null default '',
    blacklisted_by text not null default '',
    blacklisted_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

alter table public.company_blacklist enable row level security;
revoke all on table public.company_blacklist from anon, authenticated;

-- Profile: the people representing this company, shown when the company name is
-- tapped. Only the representative name and phone number are exposed.
create or replace function public.list_company_members(p_company text)
returns table (representative_name text, phone_number text)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_company text := public.valid_text(p_company, 160, 'Company name');
begin
    perform public.require_session_user();

    return query
    select u.representative_name, u.phone_number
    from public.users u
    where v_company <> ''
      and lower(trim(u.company_name)) = lower(v_company)
    order by nullif(trim(u.representative_name), ''), u.phone_number;
end;
$$;

-- Home screen gate: is this user's company blacklisted, and why?
create or replace function public.company_blacklist_for_user(p_id text)
returns table (company_name text, is_blacklisted boolean, reason text)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_company text;
    v_reason text;
    v_user_id text := public.valid_id(p_id, 'user ID');
begin
    perform public.assert_authenticated(v_user_id);

    select u.company_name into v_company
    from public.users u
    where u.id = v_user_id;

    if coalesce(trim(v_company), '') = '' then
        return query select coalesce(v_company, ''), false, '';
        return;
    end if;

    select b.reason into v_reason
    from public.company_blacklist b
    where b.company_key = lower(trim(v_company));

    return query select v_company, v_reason is not null, coalesce(v_reason, '');
end;
$$;

-- Admin panel: every company with its head count and blacklist state.
create or replace function public.list_companies(p_admin_id text)
returns table (
    company_name text,
    member_count bigint,
    is_blacklisted boolean,
    reason text,
    blacklisted_at bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_admin(p_admin_id);

    return query
    select coalesce(min(b.company_name), min(u.company_name)),
           count(u.id),
           bool_or(b.company_key is not null),
           coalesce(max(b.reason), ''),
           max(b.blacklisted_at)
    from public.users u
    left join public.company_blacklist b on b.company_key = lower(trim(u.company_name))
    where trim(u.company_name) <> ''
    group by lower(trim(u.company_name))
    order by lower(trim(u.company_name));
end;
$$;

-- Blacklist a company. The reason is required because it is what the company's
-- users are shown instead of the home screen.
create or replace function public.blacklist_company(
    p_admin_id text,
    p_company text,
    p_reason text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_company text := public.valid_text(p_company, 160, 'Company name');
    v_reason text := public.valid_text(p_reason, 500, 'Reason', true);
begin
    perform public.assert_admin(p_admin_id);

    if v_company = '' then
        raise exception 'Choose the company to blacklist.';
    end if;

    if v_reason = '' then
        raise exception 'Enter a reason for blacklisting this company.';
    end if;

    if not exists (
        select 1 from public.users u
        where lower(trim(u.company_name)) = lower(v_company)
    ) then
        raise exception 'No account is registered under that company name.';
    end if;

    insert into public.company_blacklist (
        company_key, company_name, reason, blacklisted_by, blacklisted_at
    ) values (
        lower(v_company),
        v_company,
        v_reason,
        p_admin_id,
        (extract(epoch from now()) * 1000)::bigint
    )
    on conflict (company_key) do update
    set company_name = excluded.company_name,
        reason = excluded.reason,
        blacklisted_by = excluded.blacklisted_by,
        blacklisted_at = excluded.blacklisted_at;
end;
$$;

-- Remove a blacklist, e.g. after the company settles its dues.
create or replace function public.lift_company_blacklist(
    p_admin_id text,
    p_company text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_company text := public.valid_text(p_company, 160, 'Company name');
begin
    perform public.assert_admin(p_admin_id);

    delete from public.company_blacklist b
    where b.company_key = lower(v_company);
end;
$$;

grant execute on function public.list_company_members(text) to anon, authenticated;
grant execute on function public.company_blacklist_for_user(text) to anon, authenticated;
grant execute on function public.list_companies(text) to anon, authenticated;
grant execute on function public.blacklist_company(text, text, text) to anon, authenticated;
grant execute on function public.lift_company_blacklist(text, text) to anon, authenticated;

-- Admin panel: every customer and admin account, newest first. Passwords are
-- never included in the result.
drop function if exists public.list_users_for_admin(text);
create or replace function public.list_users_for_admin(p_admin_id text)
returns table (
    id text,
    phone_number text,
    role text,
    representative_name text,
    company_name text,
    account_status text,
    created_at bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_admin(p_admin_id);

    return query
    select u.id,
           u.phone_number,
           u.role,
           coalesce(u.representative_name, ''),
           coalesce(u.company_name, ''),
           u.account_status,
           u.created_at
    from public.users u
    order by case when u.role = 'ADMIN' then 0 else 1 end,
             lower(coalesce(nullif(trim(u.representative_name), ''), u.phone_number));
end;
$$;

grant execute on function public.list_users_for_admin(text) to anon, authenticated;

-- 18. Chat ----------------------------------------------------------------
--
-- A customer chats with one admin. A conversation has exactly two
-- participants (the customer and the admin). The tables are closed to
-- clients and every read or write goes through the functions below, which
-- check that the caller is one of the two participants, so nobody else can
-- read or post to a chat.

create table if not exists public.conversations (
    id uuid primary key default gen_random_uuid(),
    customer_id text not null,
    admin_id text not null,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
    last_message_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
    unique (customer_id, admin_id)
);

create table if not exists public.messages (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.conversations (id) on delete cascade,
    sender_id text not null,
    body text not null default '',
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

-- chat_conversations lists each side newest first; the composite indexes
-- cover both the participant filter and the last_message_at sort.
drop index if exists public.conversations_customer_idx;
drop index if exists public.conversations_admin_idx;
create index if not exists conversations_customer_idx
    on public.conversations (customer_id, last_message_at desc);
create index if not exists conversations_admin_idx
    on public.conversations (admin_id, last_message_at desc);
-- read_at is 0 while the other person has not opened the chat yet. It
-- holds the time the message was read, in milliseconds.
alter table public.messages
    add column if not exists read_at bigint not null default 0;

create index if not exists messages_conversation_idx on public.messages (conversation_id, created_at);
create index if not exists messages_unread_idx on public.messages (conversation_id) where read_at = 0;

alter table public.conversations enable row level security;
alter table public.messages enable row level security;
revoke all on table public.conversations from anon, authenticated;
revoke all on table public.messages from anon, authenticated;

-- Customer side: the admins a customer may start a chat with, with the
-- number of lines of that admin the customer has not read yet.
drop function if exists public.chat_admins(text);
create or replace function public.chat_admins(p_user_id text)
returns table (admin_id text, representative_name text, phone_number text, unread bigint)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_user_id text := public.valid_id(p_user_id, 'user ID');
begin
    perform public.assert_authenticated(v_user_id);

    if not exists (select 1 from public.users u where u.id = v_user_id) then
        raise exception 'Sign in again to open your chats.';
    end if;

    return query
    select u.id,
           u.representative_name,
           u.phone_number,
           (select count(*)
            from public.messages m
            join public.conversations c on c.id = m.conversation_id
            where c.customer_id = v_user_id
              and c.admin_id = u.id
              and m.sender_id <> v_user_id
              and m.read_at = 0)
    from public.users u
    where u.role = 'ADMIN'
      and u.account_status = 'ACTIVE'
      and u.id <> v_user_id
    order by nullif(trim(u.representative_name), '') nulls last, u.phone_number;
end;
$$;

-- Opens the chat between the caller and the other person, or returns the
-- existing one. Only two participants can ever share a conversation.
create or replace function public.start_conversation(p_user_id text, p_partner_id text)
returns table (conversation_id uuid)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_caller_role text;
    v_partner_role text;
    v_customer text;
    v_admin text;
    v_id uuid;
    v_caller text := trim(coalesce(p_user_id, ''));
    v_partner text := trim(coalesce(p_partner_id, ''));
begin
    perform public.enforce_rate_limit(
        'start_conversation',
        public.request_client_ip() || '|' || left(v_caller, 128),
        60,
        60
    );

    v_caller := public.valid_id(p_user_id, 'user ID');
    v_partner := public.valid_id(p_partner_id, 'partner ID');
    perform public.assert_authenticated(v_caller);

    if v_caller = v_partner then
        raise exception 'You cannot chat with yourself.';
    end if;

    select u.role into v_caller_role
    from public.users u
    where u.id = v_caller and u.account_status = 'ACTIVE';

    if v_caller_role is null then
        raise exception 'Sign in again to open your chats.';
    end if;

    select u.role into v_partner_role
    from public.users u
    where u.id = v_partner and u.account_status = 'ACTIVE';

    if v_partner_role is null then
        raise exception 'That account is not available for chat.';
    end if;

    if v_caller_role = 'ADMIN' then
        v_admin := v_caller;
        v_customer := v_partner;
    else
        if v_partner_role <> 'ADMIN' then
            raise exception 'You can only message an admin.';
        end if;
        v_admin := v_partner;
        v_customer := v_caller;
    end if;

    insert into public.conversations (customer_id, admin_id)
    values (v_customer, v_admin)
    on conflict (customer_id, admin_id) do nothing;

    select c.id into v_id
    from public.conversations c
    where c.customer_id = v_customer and c.admin_id = v_admin;

    return query select v_id;
end;
$$;

-- Chats of the caller. Each person sees only the chats they take part in:
-- the customer and the one admin. No other admin can list them.
drop function if exists public.chat_conversations(text);
create or replace function public.chat_conversations(
    p_user_id text,
    p_limit integer default 20,
    p_offset integer default 0
)
returns table (
    conversation_id uuid,
    partner_id text,
    partner_name text,
    partner_phone text,
    last_message text,
    last_message_at bigint,
    unread bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_limit integer := least(greatest(coalesce(p_limit, 20), 1), 100);
    v_offset integer := greatest(coalesce(p_offset, 0), 0);
begin
    perform public.assert_authenticated(v_user_id);

    return query
    select c.id,
           p.id,
           p.representative_name,
           p.phone_number,
           coalesce(m.body, ''),
           c.last_message_at,
           coalesce(u.n, 0)
    from public.conversations c
    join public.users p
      on p.id = case when c.customer_id = v_user_id then c.admin_id else c.customer_id end
    left join lateral (
        select ms.body
        from public.messages ms
        where ms.conversation_id = c.id
        order by ms.created_at desc
        limit 1
    ) m on true
    left join lateral (
        select count(*) as n
        from public.messages ms
        where ms.conversation_id = c.id
          and ms.sender_id <> v_user_id
          and ms.read_at = 0
    ) u on true
    where c.customer_id = v_user_id or c.admin_id = v_user_id
    order by c.last_message_at desc
    limit v_limit offset v_offset;
end;
$$;

-- Messages of one chat. Only a participant may read them. read_at is 0
-- while the other person has not read the line yet.
drop function if exists public.list_messages(text, uuid);
drop function if exists public.chat_messages(text, uuid);
create or replace function public.chat_messages(
    p_user_id text,
    p_conversation_id uuid,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table (id uuid, sender_id text, body text, created_at bigint, read_at bigint)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_limit integer := least(greatest(coalesce(p_limit, 50), 1), 100);
    v_offset integer := greatest(coalesce(p_offset, 0), 0);
begin
    perform public.assert_authenticated(v_user_id);

    if not exists (
        select 1 from public.conversations c
        where c.id = p_conversation_id
          and (c.customer_id = v_user_id or c.admin_id = v_user_id)
    ) then
        raise exception 'This chat does not belong to you.';
    end if;

    -- Take the newest page, then show it oldest-first for the chat screen.
    return query
    select page.id, page.sender_id, page.body, page.created_at, page.read_at
    from (
        select m.id, m.sender_id, m.body, m.created_at, m.read_at
        from public.messages m
        where m.conversation_id = p_conversation_id
        order by m.created_at desc, m.id desc
        limit v_limit offset v_offset
    ) page
    order by page.created_at asc, page.id asc;
end;
$$;

-- Posts a message. Only a participant of the chat may write to it.
create or replace function public.send_chat_message(
    p_user_id text,
    p_conversation_id uuid,
    p_body text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_body text;
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text := trim(coalesce(p_user_id, ''));
begin
    perform public.enforce_rate_limit(
        'send_chat_message',
        public.request_client_ip() || '|' || left(v_user_id, 128),
        30,
        60
    );

    v_user_id := public.valid_id(p_user_id, 'user ID');
    perform public.assert_authenticated(v_user_id);
    v_body := public.valid_text(p_body, 2000, 'Message', true);

    if not exists (
        select 1 from public.conversations c
        where c.id = p_conversation_id
          and (c.customer_id = v_user_id or c.admin_id = v_user_id)
    ) then
        raise exception 'This chat does not belong to you.';
    end if;

    if v_body = '' then
        raise exception 'Type a message first.';
    end if;

    insert into public.messages (conversation_id, sender_id, body, created_at)
    values (p_conversation_id, v_user_id, v_body, v_now);

    update public.conversations c
    set last_message_at = v_now
    where c.id = p_conversation_id;
end;
$$;

-- Short names for the same calls. They keep the participant checks above.
create or replace function public.get_or_create_conversation(p_user_id text, p_partner_id text)
returns table (conversation_id uuid)
language sql
security definer
set search_path = public, pg_temp
as $$
    select * from public.start_conversation(p_user_id, p_partner_id);
$$;

create or replace function public.list_messages(
    p_user_id text,
    p_conversation_id uuid,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table (id uuid, sender_id text, body text, created_at bigint, read_at bigint)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select * from public.chat_messages(p_user_id, p_conversation_id, p_limit, p_offset);
$$;

create or replace function public.send_message(
    p_user_id text,
    p_conversation_id uuid,
    p_body text
)
returns void
language sql
security definer
set search_path = public, pg_temp
as $$
    select public.send_chat_message(p_user_id, p_conversation_id, p_body);
$$;

-- Marks every message of the other person in this chat as read. Only a
-- participant may call it. Returns the number of messages it marked.
create or replace function public.mark_messages_read(p_user_id text, p_conversation_id uuid)
returns integer
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_count integer;
    v_user_id text := public.valid_id(p_user_id, 'user ID');
begin
    perform public.assert_authenticated(v_user_id);

    if not exists (
        select 1 from public.conversations c
        where c.id = p_conversation_id
          and (c.customer_id = v_user_id or c.admin_id = v_user_id)
    ) then
        raise exception 'This chat does not belong to you.';
    end if;

    update public.messages m
    set read_at = (extract(epoch from now()) * 1000)::bigint
    where m.conversation_id = p_conversation_id
      and m.sender_id <> v_user_id
      and m.read_at = 0;

    get diagnostics v_count = row_count;
    return v_count;
end;
$$;

-- Unread messages for the caller: in one chat when p_conversation_id is
-- given, otherwise in all of their chats together.
create or replace function public.unread_count(p_user_id text, p_conversation_id uuid default null)
returns bigint
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_authenticated(p_user_id);

    return (
        select count(*)
        from public.messages m
        join public.conversations c on c.id = m.conversation_id
        where m.read_at = 0
          and m.sender_id <> p_user_id
          and (c.customer_id = p_user_id or c.admin_id = p_user_id)
          and (p_conversation_id is null or m.conversation_id = p_conversation_id)
    );
end;
$$;

grant execute on function public.chat_admins(text) to anon, authenticated;
grant execute on function public.start_conversation(text, text) to anon, authenticated;
grant execute on function public.get_or_create_conversation(text, text) to anon, authenticated;
grant execute on function public.mark_messages_read(text, uuid) to anon, authenticated;
grant execute on function public.unread_count(text, uuid) to anon, authenticated;
grant execute on function public.list_messages(text, uuid, integer, integer) to anon, authenticated;
grant execute on function public.send_message(text, uuid, text) to anon, authenticated;

-- Live push
--
-- The messages table stays closed to clients, so nobody can subscribe to its
-- rows directly: with no Supabase login there is no way to tell one caller
-- from another, and a table subscription would hand every chat to every
-- install of the app. Instead a trigger copies each new line to the Realtime
-- channel named after its chat, and only the two participants know that id.
-- The channel carries ids and text only, and the app still reads the chat
-- through list_messages, which checks the participant.

create or replace function public.broadcast_chat_message()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    -- The realtime schema is part of the Supabase project.
    perform realtime.send(
        to_jsonb(new),
        'new_message',
        'chat:' || new.conversation_id::text,
        false
    );
    return null;
end;
$$;

drop trigger if exists messages_broadcast on public.messages;
create trigger messages_broadcast
after insert on public.messages
for each row execute function public.broadcast_chat_message();
grant execute on function public.chat_conversations(text, integer, integer) to anon, authenticated;
grant execute on function public.chat_messages(text, uuid, integer, integer) to anon, authenticated;
grant execute on function public.send_chat_message(text, uuid, text) to anon, authenticated;

-- 19. Payment QR ---------------------------------------------------------
--
-- One row holds the shop's bank QR picture. It is shown to a customer while
-- their order is PAYMENT_PENDING, so the picture is kept in the public
-- `invoices` bucket. Only an admin can replace it, through set_payment_qr.

create table if not exists public.payment_settings (
    -- A single row: the flag can only be true, so no second row fits.
    setting_id boolean primary key default true check (setting_id),
    qr_url text not null default '',
    updated_by text not null default '',
    updated_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

insert into public.payment_settings (setting_id)
values (true)
on conflict (setting_id) do nothing;

alter table public.payment_settings enable row level security;
revoke all on table public.payment_settings from anon, authenticated;

-- Anyone signed in may read the QR, because every customer with a pending
-- payment needs it. An empty string means the admin has not uploaded one yet.
create or replace function public.get_payment_qr()
returns table (qr_url text)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.require_session_user();

    return query
    select coalesce(
        (select ps.qr_url from public.payment_settings ps where ps.setting_id),
        ''
    ) as qr_url;
end;
$$;

create or replace function public.set_payment_qr(
    p_admin_id text,
    p_qr_url text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_url text := public.valid_url(p_qr_url, 'payment QR image');
begin
    perform public.assert_admin(p_admin_id);

    if v_url = '' then
        raise exception 'Upload the payment QR image first.';
    end if;

    insert into public.payment_settings (setting_id, qr_url, updated_by, updated_at)
    values (
        true,
        v_url,
        p_admin_id,
        (extract(epoch from now()) * 1000)::bigint
    )
    on conflict (setting_id) do update
       set qr_url = excluded.qr_url,
           updated_by = excluded.updated_by,
           updated_at = excluded.updated_at;
end;
$$;

grant execute on function public.get_payment_qr() to anon, authenticated;
grant execute on function public.set_payment_qr(text, text) to anon, authenticated;

-- 19. Notifications -------------------------------------------------------
--
-- One row is one message for one user. The table is closed to clients (RLS
-- on, no policy, no direct grants), so a client can only reach its own rows
-- through the functions below, which take the user id and filter on it.
-- There is no Supabase Auth in this app, so there is no auth.uid() to build
-- a row policy on; the per-user check is done inside each function.

create table if not exists public.notifications (
    id uuid primary key default gen_random_uuid(),
    user_id text not null references public.users (id) on delete cascade,
    title text not null default '',
    body text not null default '',
    kind text not null default 'GENERAL',
    order_id text not null default '',
    conversation_id text not null default '',
    is_read boolean not null default false,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

alter table public.notifications
    add column if not exists conversation_id text not null default '';

create index if not exists notifications_user_idx
    on public.notifications (user_id, created_at desc);
create index if not exists notifications_unread_idx
    on public.notifications (user_id) where is_read = false;

alter table public.notifications enable row level security;
revoke all on table public.notifications from anon, authenticated;

-- One user's notifications, newest first. Only rows of p_user_id come back.
drop function if exists public.list_notifications(text);
create or replace function public.list_notifications(
    p_user_id text,
    p_limit integer default 20,
    p_offset integer default 0
)
returns table (
    id uuid,
    title text,
    body text,
    kind text,
    order_id text,
    conversation_id text,
    is_read boolean,
    created_at bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_limit integer := least(greatest(coalesce(p_limit, 20), 1), 100);
    v_offset integer := greatest(coalesce(p_offset, 0), 0);
begin
    perform public.assert_authenticated(v_user_id);

    if not exists (select 1 from public.users u where u.id = v_user_id) then
        raise exception 'Sign in again to see your notifications.';
    end if;

    return query
    select n.id, n.title, n.body, n.kind, n.order_id, n.conversation_id, n.is_read, n.created_at
    from public.notifications n
    where n.user_id = v_user_id
    order by n.created_at desc
    limit v_limit offset v_offset;
end;
$$;

-- Marks one notification as read, or all of them when p_notification_id is
-- null. Returns the number of rows changed.
create or replace function public.mark_notifications_read(
    p_user_id text,
    p_notification_id uuid default null
)
returns integer
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_count integer;
    v_user_id text := public.valid_id(p_user_id, 'user ID');
begin
    perform public.assert_authenticated(v_user_id);

    update public.notifications n
    set is_read = true
    where n.user_id = v_user_id
      and n.is_read = false
      and (p_notification_id is null or n.id = p_notification_id);

    get diagnostics v_count = row_count;
    return v_count;
end;
$$;

create or replace function public.unread_notification_count(p_user_id text)
returns bigint
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_authenticated(p_user_id);

    return (
        select count(*)
        from public.notifications n
        where n.user_id = p_user_id
          and n.is_read = false
    );
end;
$$;

-- Admin side: send one notification to one user.
create or replace function public.send_notification(
    p_admin_id text,
    p_user_id text,
    p_title text,
    p_body text,
    p_kind text default 'GENERAL',
    p_order_id text default ''
)
returns uuid
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id uuid;
    v_user_id text;
    v_title text;
    v_body text;
    v_kind text;
    v_order_id text;
begin
    perform public.assert_admin(p_admin_id);

    perform public.enforce_rate_limit('send_notification', p_admin_id, 60, 60);

    v_user_id := public.valid_id(p_user_id, 'user ID');
    v_title := public.valid_text(p_title, 120, 'Title');
    v_body := public.valid_text(p_body, 1000, 'Message', true);
    v_kind := upper(trim(coalesce(p_kind, 'GENERAL')));
    v_order_id := coalesce(public.valid_optional_id(p_order_id, 'order ID'), '');

    if v_kind !~ '^[A-Z_]{1,30}$' then
        raise exception 'Invalid notification kind.';
    end if;

    if not exists (select 1 from public.users u where u.id = v_user_id) then
        raise exception 'That user does not exist.';
    end if;

    if v_title = '' and v_body = '' then
        raise exception 'Write a title or a message.';
    end if;

    insert into public.notifications (user_id, title, body, kind, order_id)
    values (
        v_user_id,
        v_title,
        v_body,
        v_kind,
        v_order_id
    )
    returning id into v_id;

    return v_id;
end;
$$;

grant execute on function public.list_notifications(text, integer, integer) to anon, authenticated;
grant execute on function public.mark_notifications_read(text, uuid) to anon, authenticated;
grant execute on function public.unread_notification_count(text) to anon, authenticated;
grant execute on function public.send_notification(text, text, text, text, text, text) to anon, authenticated;

-- Marks one notification as read. Returns true when the row belongs to this
-- user and is read now, and false when this user has no such notification.
create or replace function public.mark_notification_read(
    p_user_id text,
    p_notification_id uuid
)
returns boolean
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_changed integer;
    v_user_id text := public.valid_id(p_user_id, 'user ID');
begin
    perform public.assert_authenticated(v_user_id);

    update public.notifications n
       set is_read = true
     where n.user_id = v_user_id
       and n.id = p_notification_id;

    get diagnostics v_changed = row_count;
    return v_changed > 0;
end;
$$;

grant execute on function public.mark_notification_read(text, uuid) to anon, authenticated;

-- 20. Notification triggers -----------------------------------------------
-- Rows are added by the database itself, so the admin and the customer get
-- news without the app calling send_notification. Both functions are security
-- definer because clients cannot insert into public.notifications.

-- One notification for the owner each time an order changes status.
create or replace function public.notify_order_status_change()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_body text;
begin
    if new.status is not distinct from old.status then
        return new;
    end if;

    v_body := case new.status
        when 'INQUIRY' then 'We received your inquiry. The shop will send you a quotation.'
        when 'QUOTED' then 'The shop sent you a quotation. Open it to check the prices.'
        when 'ORDER_RECEIVED' then 'Your order was received.'
        when 'PAYMENT_PENDING' then 'Payment is pending. Open the order to see the QR code.'
        when 'PACKING' then 'Your order is being packed.'
        when 'ON_DELIVERY_ROUTE' then 'Your order is on the way.'
        when 'DELIVERED' then 'Your order was delivered. Please confirm it.'
        when 'COMPLETED' then 'Your order is complete. Thank you.'
        when 'REFUNDED' then 'Your payment was refunded and the order is closed.'
        when 'CANCELLED' then 'Your order was cancelled. Reason: ' || coalesce(new.cancel_reason, '')
        else 'Your order status is now ' || new.status || '.'
    end;

    insert into public.notifications (user_id, title, body, kind, order_id)
    values (
        new.user_id,
        'Order ' || new.order_number,
        v_body,
        'ORDER',
        new.id
    );

    return new;
end;
$$;

drop trigger if exists orders_notify_status on public.orders;
create trigger orders_notify_status
    after update of status on public.orders
    for each row
    execute function public.notify_order_status_change();

-- A new customer message notifies only the admin of that chat, and an admin
-- reply notifies the customer. Other admins get no copy of the message.
create or replace function public.notify_chat_message()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_customer text;
    v_admin_id text;
    v_sender_name text;
    v_body text;
begin
    select c.customer_id, c.admin_id into v_customer, v_admin_id
      from public.conversations c
     where c.id = new.conversation_id;

    if v_customer is null then
        return new;
    end if;

    select coalesce(
        nullif(trim(u.representative_name), ''),
        nullif(trim(u.phone_number), ''),
        'User'
    )
      into v_sender_name
      from public.users u
     where u.id = new.sender_id;

    v_body := left(trim(coalesce(new.body, '')), 200);
    if v_body = '' then
        v_body := 'You have a new message.';
    end if;

    if new.sender_id = v_customer then
        insert into public.notifications (user_id, title, body, kind, conversation_id)
        values (
            v_admin_id,
            'New message from ' || coalesce(v_sender_name, 'User'),
            v_body,
            'CHAT',
            new.conversation_id::text
        );
    else
        insert into public.notifications (user_id, title, body, kind, conversation_id)
        values (
            v_customer,
            'New message from ' || coalesce(v_sender_name, 'User'),
            v_body,
            'CHAT',
            new.conversation_id::text
        );
    end if;

    return new;
end;
$$;

drop trigger if exists messages_notify_recipient on public.messages;
create trigger messages_notify_recipient
    after insert on public.messages
    for each row
    execute function public.notify_chat_message();

-- Low stock: tell every active admin when a product first drops to 5 or less.
-- The trigger fires on the crossing only, so the same low amount does not send
-- a new message on every change.
create or replace function public.notify_low_stock()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text;
    v_admin record;
begin
    if new.stock_quantity > 5 then
        return new;
    end if;
    if tg_op = 'UPDATE' and old.stock_quantity <= 5 then
        return new;
    end if;

    select p.name into v_name
      from public.products p
     where p.id = new.product_id;

    for v_admin in
        select u.id
          from public.users u
         where u.role = 'ADMIN'
           and u.account_status = 'ACTIVE'
    loop
        insert into public.notifications (user_id, title, body, kind)
        values (
            v_admin.id,
            'Low stock',
            coalesce(v_name, new.product_id) || ' has ' || new.stock_quantity || ' left in stock.',
            'STOCK'
        );
    end loop;

    return new;
end;
$$;

drop trigger if exists inventory_notify_low_stock on public.inventory;
create trigger inventory_notify_low_stock
    after insert or update of stock_quantity on public.inventory
    for each row
    execute function public.notify_low_stock();

-- Live badge push
--
-- The notifications table stays closed to clients, so a trigger sends each new
-- row to the Realtime channel named after its user. Only that user knows the
-- user id, so only that user follows the channel. The app still reads the
-- count through unread_notification_count.
create or replace function public.broadcast_notification()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform realtime.send(
        jsonb_build_object(
            'id', new.id,
            'title', new.title,
            'body', new.body,
            'kind', new.kind,
            'order_id', new.order_id,
            'conversation_id', new.conversation_id,
            'is_read', new.is_read,
            'created_at', new.created_at
        ),
        'new_notification',
        'notify:' || new.user_id,
        false
    );
    return null;
end;
$$;

drop trigger if exists notifications_broadcast on public.notifications;
create trigger notifications_broadcast
after insert on public.notifications
for each row execute function public.broadcast_notification();

-- 21. Push tokens ---------------------------------------------------------
--
-- One row is one platform for one user. Android devices register a Firebase
-- Cloud Messaging (FCM) token, iOS devices register an Apple Push
-- Notification service (APNs) token. The key is (user_id, platform). The
-- table stays closed to clients, so the app writes and removes its own tokens
-- only through the functions below, which take the user id and filter on it.

create table if not exists public.device_tokens (
    user_id text not null references public.users (id) on delete cascade,
    platform text not null check (platform in ('ANDROID', 'IOS')),
    token text not null,
    updated_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
    primary key (user_id, platform)
);

-- Move a table from the earlier shape (id primary key) to the key
-- (user_id, platform).
do $$
begin
    if exists (
        select 1 from information_schema.columns
        where table_schema = 'public'
          and table_name = 'device_tokens'
          and column_name = 'id'
    ) then
        alter table public.device_tokens drop constraint if exists device_tokens_pkey;
        alter table public.device_tokens drop column if exists id;
        alter table public.device_tokens add primary key (user_id, platform);
    end if;
end;
$$;

create unique index if not exists device_tokens_platform_token_key
    on public.device_tokens (platform, token);

alter table public.device_tokens enable row level security;
revoke all on table public.device_tokens from anon, authenticated;

-- Saves a device token for one user and platform. A token that belongs to an
-- earlier user moves to the new user, because one device has only one
-- signed-in user at a time.
create or replace function public.register_device_token(
    p_user_id text,
    p_platform text,
    p_token text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_platform text := upper(trim(coalesce(p_platform, '')));
    v_token text;
    v_user_id text := trim(coalesce(p_user_id, ''));
begin
    perform public.enforce_rate_limit(
        'register_device_token',
        public.request_client_ip() || '|' || left(v_user_id, 128),
        30,
        60
    );

    v_user_id := public.valid_id(p_user_id, 'user ID');
    perform public.assert_authenticated(v_user_id);
    v_token := public.valid_text(p_token, 4096, 'Device token');

    if not exists (select 1 from public.users u where u.id = v_user_id) then
        raise exception 'Sign in again to register this device.';
    end if;

    if v_platform not in ('ANDROID', 'IOS') then
        raise exception 'Unknown device platform.';
    end if;

    if v_token = '' then
        raise exception 'Missing device token.';
    end if;

    if v_token !~ '^[A-Za-z0-9:_.-]+$' then
        raise exception 'Invalid device token.';
    end if;

    delete from public.device_tokens d
    where d.platform = v_platform
      and d.token = v_token
      and d.user_id <> v_user_id;

    insert into public.device_tokens (user_id, platform, token, updated_at)
    values (v_user_id, v_platform, v_token, (extract(epoch from now()) * 1000)::bigint)
    on conflict (user_id, platform) do update
        set token = excluded.token,
            updated_at = excluded.updated_at;
end;
$$;

-- Removes a device token of p_user_id, e.g. when the user turns push off.
create or replace function public.unregister_device_token(
    p_user_id text,
    p_token text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_user_id text := trim(coalesce(p_user_id, ''));
    v_token text;
begin
    perform public.enforce_rate_limit(
        'unregister_device_token',
        public.request_client_ip() || '|' || left(v_user_id, 128),
        30,
        60
    );

    v_user_id := public.valid_id(p_user_id, 'user ID');
    perform public.assert_authenticated(v_user_id);
    v_token := public.valid_text(p_token, 4096, 'Device token');

    delete from public.device_tokens d
    where d.user_id = v_user_id
      and d.token = v_token;
end;
$$;

grant execute on function public.register_device_token(text, text, text) to anon, authenticated;
grant execute on function public.unregister_device_token(text, text) to anon, authenticated;

-- 21b. Payments ----------------------------------------------------------
--
-- One row per payment attempt for an order. Amounts and statuses are set on
-- the server, never by the client. A payment moves through:
--   PENDING -> PAID -> REFUND_PENDING -> REFUNDED
--   PENDING -> FAILED -> PAID
-- A retried payment request with the same idempotency key returns the same
-- row, so a double tap cannot create a second payment.

create table if not exists public.payments (
    id uuid primary key default gen_random_uuid(),
    order_id text not null references public.orders (id) on delete cascade,
    user_id text not null references public.users (id) on delete cascade,
    idempotency_key text not null,
    amount numeric(12, 2) not null check (amount >= 0),
    currency text not null default 'NPR' check (currency = 'NPR'),
    method text not null default 'BANK_QR' check (method in ('BANK_QR', 'CASH', 'ONLINE')),
    status text not null default 'PENDING'
        check (status in ('PENDING', 'PAID', 'FAILED', 'REFUND_PENDING', 'REFUNDED')),
    provider text not null default 'MANUAL',
    provider_payment_id text not null default '',
    reference text not null default '',
    failure_reason text not null default '',
    refund_id text not null default '',
    stock_restored boolean not null default false,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint,
    updated_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create unique index if not exists payments_order_idempotency_idx
    on public.payments (order_id, idempotency_key);
create unique index if not exists payments_provider_payment_idx
    on public.payments (provider, provider_payment_id)
    where provider_payment_id <> '';
create index if not exists payments_order_idx
    on public.payments (order_id, created_at desc);

create table if not exists public.payment_events (
    id bigserial primary key,
    payment_id uuid not null references public.payments (id) on delete cascade,
    event_type text not null,
    detail text not null default '',
    actor_id text not null default '',
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);
create index if not exists payment_events_payment_idx
    on public.payment_events (payment_id, created_at desc);

-- One row per provider webhook event. The primary key makes a retried webhook
-- safe: the same event id is applied only once.
create table if not exists public.payment_webhook_events (
    event_id text primary key,
    payment_id uuid not null references public.payments (id) on delete cascade,
    event_type text not null,
    received_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

alter table public.payments enable row level security;
revoke all on table public.payments from anon, authenticated;
alter table public.payment_events enable row level security;
revoke all on table public.payment_events from anon, authenticated;
alter table public.payment_webhook_events enable row level security;
revoke all on table public.payment_webhook_events from anon, authenticated;

-- Enforce the payment state machine even if a function forgets a check.
create or replace function public.payments_validate_status_change()
returns trigger
language plpgsql
as $$
begin
    if new.status is distinct from old.status then
        if not (
            (old.status = 'PENDING' and new.status in ('PAID', 'FAILED'))
            or (old.status = 'FAILED' and new.status = 'PAID')
            or (old.status = 'PAID' and new.status in ('REFUND_PENDING', 'REFUNDED'))
            or (old.status = 'REFUND_PENDING' and new.status in ('PAID', 'REFUNDED'))
        ) then
            raise exception 'Payment status must move from % to a valid next step.', old.status;
        end if;
    end if;
    return new;
end;
$$;

drop trigger if exists payments_status_machine on public.payments;
create trigger payments_status_machine
    before update of status on public.payments
    for each row
    execute function public.payments_validate_status_change();

-- Customer submits a payment claim after seeing the bank QR. The amount comes
-- from the order total on the server. A repeated key returns the same payment.
create or replace function public.submit_payment(
    p_user_id text,
    p_order_id text,
    p_idempotency_key text,
    p_reference text default '',
    p_method text default 'BANK_QR'
)
returns table (
    payment_id uuid,
    status text,
    amount numeric,
    method text,
    reference text,
    failure_reason text,
    created_at bigint,
    updated_at bigint
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text;
    v_order_id text;
    v_key text := trim(coalesce(p_idempotency_key, ''));
    v_reference text;
    v_method text := upper(trim(coalesce(p_method, 'BANK_QR')));
    v_order public.orders%rowtype;
    v_payment public.payments%rowtype;
    v_payment_id uuid;
begin
    v_user_id := trim(coalesce(p_user_id, ''));
    perform public.enforce_rate_limit(
        'submit_payment',
        public.request_client_ip() || '|' || left(v_user_id, 128),
        20,
        60
    );
    v_user_id := public.valid_id(p_user_id, 'user ID');
    perform public.assert_authenticated(v_user_id);
    v_order_id := public.valid_id(p_order_id, 'order ID');
    v_reference := public.valid_text(p_reference, 100, 'Payment reference');

    if char_length(v_key) < 8 or char_length(v_key) > 128 or v_key !~ '^[A-Za-z0-9_-]+$' then
        raise exception 'Invalid payment request key.';
    end if;
    if v_method not in ('BANK_QR', 'CASH', 'ONLINE') then
        raise exception 'Choose a payment method.';
    end if;

    select o.* into v_order
    from public.orders o
    where o.id = v_order_id
      for update;
    if v_order.id is null or v_order.user_id <> v_user_id then
        raise exception 'Order not found.';
    end if;

    -- Same key: return the row the first request created.
    select p.* into v_payment
    from public.payments p
    where p.order_id = v_order_id and p.idempotency_key = v_key
    limit 1;
    if v_payment.id is not null then
        return query
        select v_payment.id, v_payment.status, v_payment.amount, v_payment.method,
               v_payment.reference, v_payment.failure_reason,
               v_payment.created_at, v_payment.updated_at;
        return;
    end if;

    if v_order.status = 'REFUNDED' then
        raise exception 'This order was refunded and cannot take a new payment.';
    end if;
    if exists (
        select 1 from public.payments p
        where p.order_id = v_order_id and p.status in ('PENDING', 'PAID', 'REFUND_PENDING')
    ) then
        raise exception 'A payment for this order is already being checked.';
    end if;
    if v_order.status <> 'PAYMENT_PENDING' then
        raise exception 'This order is not waiting for payment.';
    end if;
    if v_order.total <= 0 then
        raise exception 'This order has nothing to pay.';
    end if;

    v_payment_id := gen_random_uuid();
    insert into public.payments (
        id, order_id, user_id, idempotency_key, amount, method, reference,
        status, created_at, updated_at
    ) values (
        v_payment_id, v_order_id, v_user_id, v_key, v_order.total, v_method, v_reference,
        'PENDING', v_now, v_now
    );
    insert into public.payment_events (payment_id, event_type, detail, actor_id, created_at)
    values (v_payment_id, 'CREATED', v_method, v_user_id, v_now);

    return query
    select p.id, p.status, p.amount, p.method, p.reference,
           p.failure_reason, p.created_at, p.updated_at
    from public.payments p where p.id = v_payment_id;
end;
$$;

-- Latest payment for one order. The owner or an active admin may read it.
create or replace function public.get_order_payment(
    p_actor_id text,
    p_order_id text
)
returns table (
    payment_id uuid,
    status text,
    amount numeric,
    method text,
    reference text,
    failure_reason text,
    created_at bigint,
    updated_at bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_actor_id text := public.valid_id(p_actor_id, 'user ID');
    v_order_id text := public.valid_id(p_order_id, 'order ID');
    v_owner text;
    v_is_admin boolean;
begin
    perform public.assert_authenticated(v_actor_id);

    select o.user_id into v_owner from public.orders o where o.id = v_order_id;
    select exists (
        select 1 from public.users u
        where u.id = v_actor_id and u.role = 'ADMIN' and u.account_status = 'ACTIVE'
    ) into v_is_admin;
    if v_owner is null or (v_owner <> v_actor_id and not v_is_admin) then
        raise exception 'Order not found.';
    end if;

    return query
    select p.id, p.status, p.amount, p.method, p.reference,
           p.failure_reason, p.created_at, p.updated_at
    from public.payments p
    where p.order_id = v_order_id
    order by p.created_at desc, p.id desc
    limit 1;
end;
$$;

-- Admin confirms the bank transfer arrived. Calling it again is harmless.
create or replace function public.verify_payment(
    p_admin_id text,
    p_payment_id uuid,
    p_provider_payment_id text default ''
)
returns table (
    payment_id uuid,
    status text,
    amount numeric,
    method text,
    reference text,
    failure_reason text,
    created_at bigint,
    updated_at bigint
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_admin_id text := public.valid_id(p_admin_id, 'admin ID');
    v_provider_id text := public.valid_text(p_provider_payment_id, 128, 'Provider payment ID');
    v_payment public.payments%rowtype;
    v_order_number text;
begin
    perform public.assert_admin(v_admin_id);

    select p.* into v_payment
    from public.payments p
    where p.id = p_payment_id
      for update;
    if v_payment.id is null then
        raise exception 'Payment not found.';
    end if;

    if v_payment.status = 'PAID' then
        return query
        select v_payment.id, v_payment.status, v_payment.amount, v_payment.method,
               v_payment.reference, v_payment.failure_reason,
               v_payment.created_at, v_payment.updated_at;
        return;
    end if;
    if v_payment.status not in ('PENDING', 'FAILED') then
        raise exception 'This payment cannot be confirmed now.';
    end if;

    update public.payments p
       set status = 'PAID',
           provider_payment_id = coalesce(nullif(v_provider_id, ''), p.provider_payment_id),
           failure_reason = '',
           updated_at = v_now
     where p.id = v_payment.id;
    insert into public.payment_events (payment_id, event_type, detail, actor_id, created_at)
    values (v_payment.id, 'PAID', v_provider_id, v_admin_id, v_now);

    select o.order_number into v_order_number from public.orders o where o.id = v_payment.order_id;
    insert into public.notifications (user_id, title, body, kind, order_id)
    values (
        v_payment.user_id,
        'Payment received',
        'We received your payment for order ' || coalesce(v_order_number, '') || '.',
        'PAYMENT',
        v_payment.order_id
    );

    return query
    select p.id, p.status, p.amount, p.method, p.reference,
           p.failure_reason, p.created_at, p.updated_at
    from public.payments p where p.id = v_payment.id;
end;
$$;

-- Admin marks a pending payment as failed, so the customer can try again.
create or replace function public.fail_payment(
    p_admin_id text,
    p_payment_id uuid,
    p_reason text default ''
)
returns table (
    payment_id uuid,
    status text,
    amount numeric,
    method text,
    reference text,
    failure_reason text,
    created_at bigint,
    updated_at bigint
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_admin_id text := public.valid_id(p_admin_id, 'admin ID');
    v_reason text := public.valid_text(p_reason, 200, 'Failure reason');
    v_payment public.payments%rowtype;
begin
    perform public.assert_admin(v_admin_id);

    select p.* into v_payment
    from public.payments p
    where p.id = p_payment_id
      for update;
    if v_payment.id is null then
        raise exception 'Payment not found.';
    end if;

    if v_payment.status = 'FAILED' then
        return query
        select v_payment.id, v_payment.status, v_payment.amount, v_payment.method,
               v_payment.reference, v_payment.failure_reason,
               v_payment.created_at, v_payment.updated_at;
        return;
    end if;
    if v_payment.status <> 'PENDING' then
        raise exception 'Only a pending payment can be marked as failed.';
    end if;

    update public.payments p
       set status = 'FAILED',
           failure_reason = coalesce(nullif(v_reason, ''), 'Payment was not received.'),
           updated_at = v_now
     where p.id = v_payment.id;
    insert into public.payment_events (payment_id, event_type, detail, actor_id, created_at)
    values (v_payment.id, 'FAILED', v_reason, v_admin_id, v_now);
    insert into public.notifications (user_id, title, body, kind, order_id)
    values (
        v_payment.user_id,
        'Payment not received',
        'We could not confirm your payment. Please check the details and try again.',
        'PAYMENT',
        v_payment.order_id
    );

    return query
    select p.id, p.status, p.amount, p.method, p.reference,
           p.failure_reason, p.created_at, p.updated_at
    from public.payments p where p.id = v_payment.id;
end;
$$;

-- Starts a refund before the provider API is called. The row is parked in
-- REFUND_PENDING so a provider failure can return it to PAID safely.
create or replace function public.start_refund(
    p_admin_id text,
    p_payment_id uuid
)
returns table (
    payment_id uuid,
    status text,
    order_id text,
    amount numeric,
    currency text,
    provider text,
    provider_payment_id text
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_admin_id text := public.valid_id(p_admin_id, 'admin ID');
    v_payment public.payments%rowtype;
begin
    perform public.assert_admin(v_admin_id);

    select p.* into v_payment
    from public.payments p
    where p.id = p_payment_id
      for update;
    if v_payment.id is null then
        raise exception 'Payment not found.';
    end if;
    if v_payment.status not in ('PAID', 'REFUND_PENDING', 'REFUNDED') then
        raise exception 'Only a paid payment can be refunded.';
    end if;
    if v_payment.status = 'PAID' then
        update public.payments p
           set status = 'REFUND_PENDING', updated_at = v_now
         where p.id = v_payment.id;
        insert into public.payment_events (payment_id, event_type, actor_id, created_at)
        values (v_payment.id, 'REFUND_REQUESTED', v_admin_id, v_now);
        v_payment.status := 'REFUND_PENDING';
    end if;

    return query
    select v_payment.id, v_payment.status, v_payment.order_id, v_payment.amount,
           v_payment.currency, v_payment.provider, v_payment.provider_payment_id;
end;
$$;

-- A provider refund call failed: put the payment back to PAID so it can be tried again.
create or replace function public.fail_refund(
    p_admin_id text,
    p_payment_id uuid,
    p_reason text default ''
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_admin_id text := public.valid_id(p_admin_id, 'admin ID');
    v_reason text := public.valid_text(p_reason, 200, 'Refund failure reason');
    v_payment public.payments%rowtype;
begin
    perform public.assert_admin(v_admin_id);

    select p.* into v_payment
    from public.payments p
    where p.id = p_payment_id
      for update;
    if v_payment.id is null then
        raise exception 'Payment not found.';
    end if;
    if v_payment.status = 'REFUND_PENDING' then
        update public.payments p
           set status = 'PAID', updated_at = v_now
         where p.id = v_payment.id;
        insert into public.payment_events (payment_id, event_type, detail, actor_id, created_at)
        values (v_payment.id, 'REFUND_FAILED', v_reason, v_admin_id, v_now);
    end if;
end;
$$;

-- Shared refund finalizer. It flips the payment to REFUNDED, closes the order
-- as REFUNDED, and restores reserved stock once when the goods have not left.
create or replace function public.finalize_payment_refund(
    p_payment_id uuid,
    p_refund_id text,
    p_actor_id text
)
returns table (
    payment_id uuid,
    status text,
    order_id text,
    order_status text
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_refund_id text := public.valid_text(p_refund_id, 128, 'Refund ID');
    v_payment public.payments%rowtype;
    v_order public.orders%rowtype;
begin
    select p.* into v_payment
    from public.payments p
    where p.id = p_payment_id
      for update;
    if v_payment.id is null then
        raise exception 'Payment not found.';
    end if;

    if v_payment.status = 'REFUNDED' then
        select o.* into v_order from public.orders o where o.id = v_payment.order_id;
        return query select v_payment.id, v_payment.status, v_payment.order_id, v_order.status;
        return;
    end if;
    if v_payment.status not in ('PAID', 'REFUND_PENDING') then
        raise exception 'Only a paid payment can be refunded.';
    end if;

    select o.* into v_order
    from public.orders o
    where o.id = v_payment.order_id
      for update;

    -- Return reserved stock only when the order has not been delivered yet.
    if not v_payment.stock_restored and v_order.status not in ('DELIVERED', 'COMPLETED') then
        update public.inventory i
           set stock_quantity = i.stock_quantity + oi.quantity,
               updated_at = v_now
          from public.order_items oi
         where oi.order_id = v_payment.order_id
           and oi.product_id = i.product_id;
    end if;

    update public.payments p
       set status = 'REFUNDED',
           refund_id = coalesce(nullif(v_refund_id, ''), p.refund_id),
           stock_restored = true,
           updated_at = v_now
     where p.id = v_payment.id;

    update public.orders o
       set status = 'REFUNDED', updated_at = v_now
     where o.id = v_payment.order_id
       and o.status <> 'REFUNDED';

    insert into public.payment_events (payment_id, event_type, detail, actor_id, created_at)
    values (v_payment.id, 'REFUNDED', v_refund_id, coalesce(p_actor_id, ''), v_now);

    return query
    select v_payment.id, 'REFUNDED'::text, v_payment.order_id, 'REFUNDED'::text;
end;
$$;

revoke all on function public.finalize_payment_refund(uuid, text, text) from public, anon, authenticated;

-- Completes a refund after the provider accepted it, or after the admin sent
-- the money back for an offline bank payment.
create or replace function public.complete_refund(
    p_admin_id text,
    p_payment_id uuid,
    p_refund_id text default ''
)
returns table (
    payment_id uuid,
    status text,
    amount numeric,
    method text,
    reference text,
    failure_reason text,
    created_at bigint,
    updated_at bigint
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_admin_id text := public.valid_id(p_admin_id, 'admin ID');
begin
    perform public.assert_admin(v_admin_id);
    perform 1 from public.finalize_payment_refund(p_payment_id, p_refund_id, v_admin_id);
    return query
    select p.id, p.status, p.amount, p.method, p.reference,
           p.failure_reason, p.created_at, p.updated_at
    from public.payments p where p.id = p_payment_id;
end;
$$;

-- Admin refunds a paid order in one step (offline bank transfer).
create or replace function public.refund_payment(
    p_admin_id text,
    p_payment_id uuid,
    p_refund_id text default ''
)
returns table (
    payment_id uuid,
    status text,
    amount numeric,
    method text,
    reference text,
    failure_reason text,
    created_at bigint,
    updated_at bigint
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_admin_id text := public.valid_id(p_admin_id, 'admin ID');
    v_provider text;
begin
    perform public.assert_admin(v_admin_id);
    select p.provider into v_provider from public.payments p where p.id = p_payment_id;
    if v_provider is not null and v_provider <> 'MANUAL' then
        raise exception 'Use the provider refund endpoint for this payment.';
    end if;
    perform 1 from public.finalize_payment_refund(p_payment_id, p_refund_id, v_admin_id);
    return query
    select p.id, p.status, p.amount, p.method, p.reference,
           p.failure_reason, p.created_at, p.updated_at
    from public.payments p where p.id = p_payment_id;
end;
$$;

-- Applies a verified provider webhook event. Only the service role may call
-- this function. The event id is stored once; a retry returns the current row.
create or replace function public.apply_payment_webhook(
    p_event_id text,
    p_event_type text,
    p_payment_id uuid default null,
    p_provider_payment_id text default '',
    p_amount numeric default null,
    p_currency text default 'NPR',
    p_refund_id text default '',
    p_failure_reason text default ''
)
returns table (
    payment_id uuid,
    status text,
    order_id text,
    order_status text
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_event_id text := trim(coalesce(p_event_id, ''));
    v_event_type text := lower(trim(coalesce(p_event_type, '')));
    v_provider_id text := public.valid_text(p_provider_payment_id, 128, 'Provider payment ID');
    v_refund_id text := public.valid_text(p_refund_id, 128, 'Refund ID');
    v_reason text := public.valid_text(p_failure_reason, 200, 'Failure reason');
    v_currency text := upper(trim(coalesce(p_currency, '')));
    v_payment public.payments%rowtype;
    v_inserted integer := 0;
    v_order_status text;
begin
    if char_length(v_event_id) < 3 or char_length(v_event_id) > 128
       or v_event_id !~ '^[A-Za-z0-9_.:-]+$' then
        raise exception 'Invalid webhook event ID.';
    end if;
    if v_event_type not in ('payment.paid', 'payment.failed', 'payment.refunded') then
        raise exception 'Unknown payment event.';
    end if;
    if v_currency <> 'NPR' then
        raise exception 'Payment currency does not match.';
    end if;

    select p.* into v_payment
    from public.payments p
    where (p_payment_id is not null and p.id = p_payment_id)
       or (v_provider_id <> '' and p.provider_payment_id = v_provider_id)
    order by case when p_payment_id is not null and p.id = p_payment_id then 0 else 1 end
    limit 1
    for update;
    if v_payment.id is null then
        raise exception 'Payment not found.';
    end if;
    if p_amount is null or p_amount <> v_payment.amount then
        raise exception 'Payment amount does not match.';
    end if;

    insert into public.payment_webhook_events (event_id, payment_id, event_type, received_at)
    values (v_event_id, v_payment.id, v_event_type, v_now)
    on conflict (event_id) do nothing;
    get diagnostics v_inserted = row_count;
    if v_inserted = 0 then
        select o.status into v_order_status from public.orders o where o.id = v_payment.order_id;
        return query select v_payment.id, v_payment.status, v_payment.order_id, v_order_status;
        return;
    end if;

    if v_event_type = 'payment.paid' then
        if v_payment.status in ('PENDING', 'FAILED') then
            update public.payments p
               set status = 'PAID',
                   provider_payment_id = coalesce(nullif(v_provider_id, ''), p.provider_payment_id),
                   failure_reason = '',
                   updated_at = v_now
             where p.id = v_payment.id;
            insert into public.payment_events (payment_id, event_type, detail, actor_id, created_at)
            values (v_payment.id, 'PAID', v_provider_id, 'webhook', v_now);
            update public.payments p set provider_payment_id = coalesce(nullif(v_provider_id, ''), p.provider_payment_id)
             where p.id = v_payment.id;
        elsif v_payment.status not in ('PAID') then
            raise exception 'Payment cannot be marked paid.';
        end if;
    elsif v_event_type = 'payment.failed' then
        if v_payment.status = 'PENDING' then
            update public.payments p
               set status = 'FAILED',
                   failure_reason = coalesce(nullif(v_reason, ''), 'Payment failed.'),
                   updated_at = v_now
             where p.id = v_payment.id;
            insert into public.payment_events (payment_id, event_type, detail, actor_id, created_at)
            values (v_payment.id, 'FAILED', v_reason, 'webhook', v_now);
        elsif v_payment.status <> 'FAILED' then
            raise exception 'Payment cannot be marked failed.';
        end if;
    else
        -- payment.refunded
        if v_payment.status in ('PENDING', 'FAILED') then
            raise exception 'Payment cannot be refunded.';
        end if;
        if v_provider_id <> '' then
            update public.payments p
               set provider_payment_id = v_provider_id
             where p.id = v_payment.id
               and p.provider_payment_id = '';
        end if;
        perform 1 from public.finalize_payment_refund(v_payment.id, v_refund_id, 'webhook');
    end if;

    select p.status into v_payment.status from public.payments p where p.id = v_payment.id;
    select o.status into v_order_status from public.orders o where o.id = v_payment.order_id;
    return query select v_payment.id, v_payment.status, v_payment.order_id, v_order_status;
end;
$$;

grant execute on function public.submit_payment(text, text, text, text, text) to anon, authenticated;
grant execute on function public.get_order_payment(text, text) to anon, authenticated;
grant execute on function public.verify_payment(text, uuid, text) to anon, authenticated;
grant execute on function public.fail_payment(text, uuid, text) to anon, authenticated;
grant execute on function public.start_refund(text, uuid) to anon, authenticated;
grant execute on function public.fail_refund(text, uuid, text) to anon, authenticated;
grant execute on function public.complete_refund(text, uuid, text) to anon, authenticated;
grant execute on function public.refund_payment(text, uuid, text) to anon, authenticated;
revoke all on function public.apply_payment_webhook(text, text, uuid, text, numeric, text, text, text) from public, anon, authenticated;
grant execute on function public.apply_payment_webhook(text, text, uuid, text, numeric, text, text, text) to service_role;

-- 22. Push webhook --------------------------------------------------------
--
-- Each new notification row is sent to the send-push Edge Function. That
-- function looks up the user's device tokens and sends FCM/APNs pushes. FCM
-- and APNs show the phone notification by themselves, so the notification
-- arrives even when the app is not running.
--
-- The Authorization header uses a server-side secret key. That key is stored in
-- Supabase Vault as `send_push_service_key`; it is never written in this schema
-- or shipped in the app. If the secret is missing, pushes are skipped. The
-- Firebase and Apple credentials stay in the Edge Function secrets.

create or replace function public.notify_push_webhook()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_service_key text;
begin
    begin
        select s.decrypted_secret
          into v_service_key
          from vault.decrypted_secrets s
         where s.name = 'send_push_service_key'
         limit 1;
    exception when others then
        v_service_key := null;
    end;
    if v_service_key is null or v_service_key = '' then
        return new;
    end if;
    perform net.http_post(
        'https://iikqpwbshgseoyrjeogb.supabase.co/functions/v1/send-push',
        jsonb_build_object(
            'type', 'INSERT',
            'table', 'notifications',
            'schema', 'public',
            'record', to_jsonb(new)
        ),
        '{}'::jsonb,
        jsonb_build_object(
            'Content-Type', 'application/json',
            'Authorization', 'Bearer ' || v_service_key
        ),
        5000
    );
    return new;
end;
$$;

revoke all on function public.notify_push_webhook() from public, anon, authenticated;

-- pg_net is part of Supabase; a plain local database may not have it, so the
-- trigger is made only where the net.http_post function exists.
do $$
begin
    if exists (
        select 1
          from pg_proc p
          join pg_namespace n on n.oid = p.pronamespace
         where n.nspname = 'net'
           and p.proname = 'http_post'
    ) then
        drop trigger if exists notifications_push_webhook on public.notifications;
        create trigger notifications_push_webhook
            after insert on public.notifications
            for each row
            execute function public.notify_push_webhook();
    end if;
end;
$$;

-- 23. Email webhook -------------------------------------------------------
--
-- Each new notification row is also sent to the send-email Edge Function.
-- That function looks up the user's optional email and calls the email API.
-- The secret stays in Supabase Vault as `send_email_service_key`; it falls
-- back to `send_push_service_key` when both functions share one key. If the
-- secret or the email API is missing, mail is skipped and nothing fails.

create or replace function public.notify_email_webhook()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_service_key text;
begin
    begin
        select s.decrypted_secret
          into v_service_key
          from vault.decrypted_secrets s
         where s.name = 'send_email_service_key'
         limit 1;
    exception when others then
        v_service_key := null;
    end;
    if v_service_key is null or v_service_key = '' then
        begin
            select s.decrypted_secret
              into v_service_key
              from vault.decrypted_secrets s
             where s.name = 'send_push_service_key'
             limit 1;
        exception when others then
            v_service_key := null;
        end;
    end if;
    if v_service_key is null or v_service_key = '' then
        return new;
    end if;
    perform net.http_post(
        'https://iikqpwbshgseoyrjeogb.supabase.co/functions/v1/send-email',
        jsonb_build_object(
            'type', 'INSERT',
            'table', 'notifications',
            'schema', 'public',
            'record', to_jsonb(new)
        ),
        '{}'::jsonb,
        jsonb_build_object(
            'Content-Type', 'application/json',
            'Authorization', 'Bearer ' || v_service_key
        ),
        5000
    );
    return new;
end;
$$;

revoke all on function public.notify_email_webhook() from public, anon, authenticated;

do $$
begin
    if exists (
        select 1
          from pg_proc p
          join pg_namespace n on n.oid = p.pronamespace
         where n.nspname = 'net'
           and p.proname = 'http_post'
    ) then
        drop trigger if exists notifications_email_webhook on public.notifications;
        create trigger notifications_email_webhook
            after insert on public.notifications
            for each row
            execute function public.notify_email_webhook();
    end if;
end;
$$;

-- 24. Admin analytics -----------------------------------------------------
--
-- One row of live business numbers for the admin dashboard. Only an ACTIVE
-- ADMIN can call it. It reads the same tables the app writes, so the numbers
-- always match the order list, payment list and stock shown on screen.

drop function if exists public.admin_analytics(text);
-- The return type gained catalog columns, so the old function is dropped first.
drop function if exists public.admin_analytics(text);

create or replace function public.admin_analytics(p_admin_id text)
returns table (
    total_users bigint,
    total_customers bigint,
    total_admins bigint,
    new_users_30d bigint,
    total_orders bigint,
    open_orders bigint,
    completed_orders bigint,
    refunded_orders bigint,
    orders_30d bigint,
    order_value_total numeric,
    paid_revenue numeric,
    refunded_amount numeric,
    pending_payments bigint,
    failed_payments bigint,
    low_stock_products bigint,
    out_of_stock_products bigint,
    total_products bigint,
    total_brands bigint,
    total_categories bigint,
    total_grades bigint,
    active_deals bigint,
    generated_at bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_since bigint := v_now - 30::bigint * 86400000;
begin
    perform public.assert_admin(p_admin_id);

    return query
    select
        (select count(*) from public.users),
        (select count(*) from public.users u where u.role = 'CUSTOMER'),
        (select count(*) from public.users u where u.role = 'ADMIN'),
        (select count(*) from public.users u where u.created_at >= v_since),
        (select count(*) from public.orders o
          where o.status not in ('INQUIRY', 'QUOTED')),
        (select count(*) from public.orders o
          where o.status not in ('INQUIRY', 'QUOTED', 'COMPLETED', 'REFUNDED')),
        (select count(*) from public.orders o where o.status = 'COMPLETED'),
        (select count(*) from public.orders o where o.status = 'REFUNDED'),
        (select count(*) from public.orders o
          where o.ordered_at >= v_since
            and o.status not in ('INQUIRY', 'QUOTED')),
        (select coalesce(sum(o.total), 0) from public.orders o
          where o.status not in ('INQUIRY', 'QUOTED', 'REFUNDED')),
        (select coalesce(sum(p.amount), 0) from public.payments p
          where p.status = 'PAID'),
        (select coalesce(sum(p.amount), 0) from public.payments p
          where p.status = 'REFUNDED'),
        (select count(*) from public.payments p
          where p.status in ('PENDING', 'REFUND_PENDING')),
        (select count(*) from public.payments p where p.status = 'FAILED'),
        (select count(*) from public.products pr
           left join public.inventory i on i.product_id = pr.id
          where pr.is_active
            and coalesce(i.stock_quantity, 0) between 1 and 5),
        (select count(*) from public.products pr
           left join public.inventory i on i.product_id = pr.id
          where pr.is_active and coalesce(i.stock_quantity, 0) = 0),
        (select count(*) from public.products),
        (select count(*) from public.brands),
        (select count(*) from public.categories),
        (select count(*) from public.grades),
        (select count(*) from public.active_deals),
        v_now;
end;
$$;

grant execute on function public.admin_analytics(text) to anon, authenticated;
