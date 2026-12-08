-- Shubham Power Connect - Supabase schema
--
-- Run this once in the Supabase SQL editor (or `supabase db execute -f supabase/schema.sql`).
-- It expects a fresh database: the app's `users` table here replaces the old
-- Firebase-shaped table from schema.sql.

create schema if not exists extensions;
create extension if not exists pgcrypto with schema extensions;

-- 1. Users ---------------------------------------------------------------

create table if not exists public.users (
    id text primary key,
    phone_number text not null unique,
    role text not null default 'CUSTOMER',
    password_hash text,
    representative_name text,
    company_name text,
    vat_number text,
    location_address text,
    location_latitude double precision not null default 0,
    location_longitude double precision not null default 0,
    photo_url text,
    account_status text not null default 'ACTIVE',
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists users_phone_number_idx on public.users (phone_number);

-- The table may already exist from an earlier run, so add the location columns here too.
alter table public.users add column if not exists location_latitude double precision not null default 0;
alter table public.users add column if not exists location_longitude double precision not null default 0;

-- No direct table access for clients: signup/login/profile go through the
-- SECURITY DEFINER functions below, so password hashes are never exposed.
alter table public.users enable row level security;
revoke all on table public.users from anon, authenticated;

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
    v_id text := coalesce(
        nullif(trim(p_id), ''),
        'user_' || right(regexp_replace(v_phone, '\D', '', 'g'), 10)
    );
begin
    if length(regexp_replace(v_phone, '\D', '', 'g')) < 10 then
        raise exception 'Enter a valid phone number, e.g. 98XXXXXXXX';
    end if;

    if coalesce(trim(p_password), '') = '' then
        raise exception 'Please set a password';
    end if;

    if exists (
        select 1 from public.users u
        where u.id = v_id or u.phone_number = v_phone
    ) then
        raise exception 'An account with this phone number already exists.';
    end if;

    insert into public.users (id, phone_number, role, password_hash, created_at)
    values (
        v_id,
        v_phone,
        'CUSTOMER',
        crypt(p_password, gen_salt('bf')),
        (extract(epoch from now()) * 1000)::bigint
    );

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
begin
    return query
    select u.id, u.phone_number, u.role
    from public.users u
    where u.phone_number = trim(coalesce(p_phone, ''))
      and u.password_hash is not null
      and u.password_hash = crypt(coalesce(p_password, ''), u.password_hash);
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
begin
    if v_vat <> '' and v_vat !~ '^[0-9]{9}$' then
        raise exception 'VAT number must be exactly 9 digits.';
    end if;

    update public.users u
    set representative_name = coalesce(nullif(trim(p_name), ''), u.representative_name),
        company_name = coalesce(nullif(trim(p_company), ''), u.company_name),
        vat_number = coalesce(nullif(v_vat, ''), u.vat_number),
        location_address = coalesce(nullif(trim(p_location), ''), u.location_address),
        location_latitude = case when coalesce(p_latitude, 0) <> 0 then p_latitude else u.location_latitude end,
        location_longitude = case when coalesce(p_longitude, 0) <> 0 then p_longitude else u.location_longitude end,
        photo_url = coalesce(nullif(trim(p_photo_url), ''), u.photo_url)
    where u.id = p_id;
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
    v_id text := 'user_' || right(regexp_replace(v_phone, '\D', '', 'g'), 10);
begin
    if not exists (
        select 1 from public.users u
        where u.id = p_admin_id and u.role = 'ADMIN' and u.account_status = 'ACTIVE'
    ) then
        raise exception 'Only an admin can create admin accounts.';
    end if;

    if length(regexp_replace(v_phone, '\D', '', 'g')) < 10 then
        raise exception 'Enter a valid phone number, e.g. 98XXXXXXXX';
    end if;

    if coalesce(trim(p_password), '') = '' then
        raise exception 'Please set a password';
    end if;

    if exists (
        select 1 from public.users u
        where u.id = v_id or u.phone_number = v_phone
    ) then
        raise exception 'An account with this phone number already exists.';
    end if;

    insert into public.users (id, phone_number, role, password_hash, created_at)
    values (
        v_id,
        v_phone,
        'ADMIN',
        crypt(p_password, gen_salt('bf')),
        (extract(epoch from now()) * 1000)::bigint
    );

    return query select u.id, u.phone_number, u.role from public.users u where u.id = v_id;
end;
$$;

grant execute on function public.register_user(text, text, text) to anon, authenticated;
grant execute on function public.verify_login(text, text) to anon, authenticated;
grant execute on function public.save_profile(text, text, text, text, text, text, double precision, double precision) to anon, authenticated;
grant execute on function public.create_admin(text, text, text) to anon, authenticated;

-- 6. Profile picture storage --------------------------------------------

insert into storage.buckets (id, name, public)
values ('profile_pictures', 'profile_pictures', true)
on conflict (id) do update set public = true;

drop policy if exists "Profile pictures are publicly readable" on storage.objects;
create policy "Profile pictures are publicly readable"
    on storage.objects for select
    to anon, authenticated
    using (bucket_id = 'profile_pictures');

drop policy if exists "Profile pictures can be uploaded" on storage.objects;
create policy "Profile pictures can be uploaded"
    on storage.objects for insert
    to anon, authenticated
    with check (bucket_id = 'profile_pictures');

drop policy if exists "Profile pictures can be replaced" on storage.objects;
create policy "Profile pictures can be replaced"
    on storage.objects for update
    to anon, authenticated
    using (bucket_id = 'profile_pictures')
    with check (bucket_id = 'profile_pictures');
