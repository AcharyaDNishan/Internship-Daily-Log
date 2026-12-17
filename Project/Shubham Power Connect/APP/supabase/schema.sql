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
    password_hash text not null default '',
    representative_name text not null default '',
    company_name text not null default '',
    vat_number text not null default '',
    location_address text not null default '',
    location_latitude double precision not null default 0,
    location_longitude double precision not null default 0,
    photo_url text not null default '',
    account_status text not null default 'ACTIVE',
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists users_phone_number_idx on public.users (phone_number);
create index if not exists users_vat_number_idx on public.users (vat_number);

-- The table may already exist from an earlier run, so add the location columns here too.
alter table public.users add column if not exists location_latitude double precision not null default 0;
alter table public.users add column if not exists location_longitude double precision not null default 0;

-- No column in this table is nullable. Rows written by an earlier version of
-- this script may still hold NULLs, so fill them with the column default before
-- the NOT NULL constraints are applied.
update public.users set password_hash = '' where password_hash is null;
update public.users set representative_name = '' where representative_name is null;
update public.users set company_name = '' where company_name is null;
update public.users set vat_number = '' where vat_number is null;
update public.users set location_address = '' where location_address is null;
update public.users set photo_url = '' where photo_url is null;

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
      and u.password_hash <> ''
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
    v_company text;
begin
    if v_vat <> '' and v_vat !~ '^[0-9]{9}$' then
        raise exception 'VAT number must be exactly 9 digits.';
    end if;

    -- The VAT number and company name the row will have once this save lands.
    select coalesce(nullif(v_vat, ''), u.vat_number),
           coalesce(nullif(trim(p_company), ''), u.company_name)
    into v_vat, v_company
    from public.users u
    where u.id = p_id;

    -- A VAT number belongs to one company. Another account may only reuse it
    -- when it reports that same company name; otherwise the profile is not saved.
    if coalesce(v_vat, '') <> '' and exists (
        select 1
        from public.users o
        where o.vat_number = v_vat
          and o.id <> p_id
          and lower(trim(o.company_name)) <> lower(trim(coalesce(v_company, '')))
    ) then
        raise exception 'This VAT number is already registered to a different company.';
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
    photo_url text
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select u.id, u.phone_number, u.role,
           u.representative_name, u.company_name, u.vat_number,
           u.location_address, u.location_latitude, u.location_longitude,
           u.photo_url
    from public.users u
    where u.id = p_id;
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
grant execute on function public.get_profile(text) to anon, authenticated;
grant execute on function public.create_admin(text, text, text) to anon, authenticated;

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
    if not exists (
        select 1 from public.users u
        where u.id = p_id and u.role = 'ADMIN' and u.account_status = 'ACTIVE'
    ) then
        raise exception 'Only an admin can manage the catalog.';
    end if;
end;
$$;

-- Reads -------------------------------------------------------------------

create or replace function public.list_brands()
returns table (id text, name text, country_of_origin text, is_active boolean)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select b.id, b.name, b.country_of_origin, b.is_active
    from public.brands b
    order by b.is_active desc, lower(b.name);
$$;

create or replace function public.list_categories()
returns table (
    id text,
    name text,
    is_brand_exclusive boolean,
    associated_brand_id text,
    associated_brand_name text,
    is_active boolean
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select c.id, c.name, c.is_brand_exclusive, c.associated_brand_id, b.name, c.is_active
    from public.categories c
    left join public.brands b on b.id = c.associated_brand_id
    order by c.is_active desc, lower(c.name);
$$;

create or replace function public.list_grades()
returns table (
    id text,
    name text,
    is_brand_exclusive boolean,
    associated_brand_id text,
    associated_brand_name text,
    is_active boolean
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select g.id, g.name, g.is_brand_exclusive, g.associated_brand_id, b.name, g.is_active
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
    v_name text := trim(coalesce(p_name, ''));
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a brand name.';
    end if;

    if exists (select 1 from public.brands b where lower(b.name) = lower(v_name)) then
        raise exception 'A brand with this name already exists.';
    end if;

    insert into public.brands (name, country_of_origin)
    values (v_name, trim(coalesce(p_country, '')));
end;
$$;

create or replace function public.update_brand(
    p_admin_id text,
    p_id text,
    p_name text,
    p_country text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text := trim(coalesce(p_name, ''));
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a brand name.';
    end if;

    if not exists (select 1 from public.brands b where b.id = p_id) then
        raise exception 'Brand not found.';
    end if;

    if exists (
        select 1 from public.brands b
        where lower(b.name) = lower(v_name) and b.id <> p_id
    ) then
        raise exception 'A brand with this name already exists.';
    end if;

    update public.brands
    set name = v_name,
        country_of_origin = trim(coalesce(p_country, ''))
    where id = p_id;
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
begin
    perform public.assert_admin(p_admin_id);

    update public.brands set is_active = coalesce(p_is_active, true) where id = p_id;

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
    v_name text := trim(coalesce(p_name, ''));
    v_exclusive boolean := coalesce(p_is_brand_exclusive, false);
    v_brand_id text := nullif(trim(coalesce(p_brand_id, '')), '');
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

create or replace function public.update_category(
    p_admin_id text,
    p_id text,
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
    v_name text := trim(coalesce(p_name, ''));
    v_exclusive boolean := coalesce(p_is_brand_exclusive, false);
    v_brand_id text := nullif(trim(coalesce(p_brand_id, '')), '');
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a category name.';
    end if;

    if not exists (select 1 from public.categories c where c.id = p_id) then
        raise exception 'Category not found.';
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
        where lower(c.name) = lower(v_name) and c.id <> p_id
    ) then
        raise exception 'A category with this name already exists.';
    end if;

    update public.categories
    set name = v_name,
        is_brand_exclusive = v_exclusive,
        associated_brand_id = v_brand_id
    where id = p_id;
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
begin
    perform public.assert_admin(p_admin_id);

    update public.categories set is_active = coalesce(p_is_active, true) where id = p_id;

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
    v_name text := trim(coalesce(p_name, ''));
    v_exclusive boolean := coalesce(p_is_brand_exclusive, false);
    v_brand_id text := nullif(trim(coalesce(p_brand_id, '')), '');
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

create or replace function public.update_grade(
    p_admin_id text,
    p_id text,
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
    v_name text := trim(coalesce(p_name, ''));
    v_exclusive boolean := coalesce(p_is_brand_exclusive, false);
    v_brand_id text := nullif(trim(coalesce(p_brand_id, '')), '');
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a grade name.';
    end if;

    if not exists (select 1 from public.grades g where g.id = p_id) then
        raise exception 'Grade not found.';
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
        where lower(g.name) = lower(v_name) and g.id <> p_id
    ) then
        raise exception 'A grade with this name already exists.';
    end if;

    update public.grades
    set name = v_name,
        is_brand_exclusive = v_exclusive,
        associated_brand_id = v_brand_id
    where id = p_id;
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
begin
    perform public.assert_admin(p_admin_id);

    update public.grades set is_active = coalesce(p_is_active, true) where id = p_id;

    if not found then
        raise exception 'Grade not found.';
    end if;
end;
$$;

grant execute on function public.list_brands() to anon, authenticated;
grant execute on function public.list_categories() to anon, authenticated;
grant execute on function public.list_grades() to anon, authenticated;
grant execute on function public.create_brand(text, text, text) to anon, authenticated;
grant execute on function public.update_brand(text, text, text, text) to anon, authenticated;
grant execute on function public.set_brand_active(text, text, boolean) to anon, authenticated;
grant execute on function public.create_category(text, text, boolean, text) to anon, authenticated;
grant execute on function public.update_category(text, text, text, boolean, text) to anon, authenticated;
grant execute on function public.set_category_active(text, text, boolean) to anon, authenticated;
grant execute on function public.create_grade(text, text, boolean, text) to anon, authenticated;
grant execute on function public.update_grade(text, text, text, boolean, text) to anon, authenticated;
grant execute on function public.set_grade_active(text, text, boolean) to anon, authenticated;

-- 7. Products --------------------------------------------------------------
--
-- Products reference a brand, category and grade. A category or grade that is
-- exclusive to a brand can only be used for products of that brand.

create table if not exists public.products (
    id text primary key default gen_random_uuid()::text,
    name text not null,
    description text not null default '',
    brand_id text not null references public.brands (id),
    category_id text not null references public.categories (id),
    grade_id text not null references public.grades (id),
    price numeric(12, 2) not null default 0 check (price >= 0),
    image_url text not null default '',
    is_active boolean not null default true,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists products_brand_idx on public.products (brand_id);
create index if not exists products_category_idx on public.products (category_id);
create index if not exists products_grade_idx on public.products (grade_id);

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
    if not exists (select 1 from public.brands b where b.id = p_brand_id) then
        raise exception 'Brand not found.';
    end if;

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
    stock_quantity integer
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select p.id, p.name, p.description,
           p.brand_id, b.name,
           p.category_id, c.name,
           p.grade_id, g.name,
           p.price, p.image_url, p.is_active,
           coalesce(i.stock_quantity, 0)
    from public.products p
    join public.brands b on b.id = p.brand_id
    join public.categories c on c.id = p.category_id
    join public.grades g on g.id = p.grade_id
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
    v_name text := trim(coalesce(p_name, ''));
    v_brand_id text := nullif(trim(coalesce(p_brand_id, '')), '');
    v_category_id text := nullif(trim(coalesce(p_category_id, '')), '');
    v_grade_id text := nullif(trim(coalesce(p_grade_id, '')), '');
    v_price numeric := coalesce(p_price, 0);
    v_stock integer := coalesce(p_stock_quantity, 0);
    v_product_id text;
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a product name.';
    end if;

    if v_price < 0 then
        raise exception 'Price cannot be negative.';
    end if;

    if v_stock < 0 then
        raise exception 'Stock cannot be negative.';
    end if;

    perform public.assert_product_relations(v_brand_id, v_category_id, v_grade_id);

    insert into public.products (
        name, description, brand_id, category_id, grade_id, price, image_url
    )
    values (
        v_name,
        trim(coalesce(p_description, '')),
        v_brand_id,
        v_category_id,
        v_grade_id,
        v_price,
        trim(coalesce(p_image_url, ''))
    )
    returning id into v_product_id;

    insert into public.inventory (product_id, stock_quantity, updated_at)
    values (v_product_id, v_stock, (extract(epoch from now()) * 1000)::bigint);
end;
$$;

create or replace function public.update_product(
    p_admin_id text,
    p_id text,
    p_name text,
    p_description text,
    p_brand_id text,
    p_category_id text,
    p_grade_id text,
    p_price numeric,
    p_image_url text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_name text := trim(coalesce(p_name, ''));
    v_brand_id text := nullif(trim(coalesce(p_brand_id, '')), '');
    v_category_id text := nullif(trim(coalesce(p_category_id, '')), '');
    v_grade_id text := nullif(trim(coalesce(p_grade_id, '')), '');
    v_price numeric := coalesce(p_price, 0);
begin
    perform public.assert_admin(p_admin_id);

    if v_name = '' then
        raise exception 'Enter a product name.';
    end if;

    if not exists (select 1 from public.products p where p.id = p_id) then
        raise exception 'Product not found.';
    end if;

    if v_price < 0 then
        raise exception 'Price cannot be negative.';
    end if;

    perform public.assert_product_relations(v_brand_id, v_category_id, v_grade_id);

    update public.products
    set name = v_name,
        description = trim(coalesce(p_description, '')),
        brand_id = v_brand_id,
        category_id = v_category_id,
        grade_id = v_grade_id,
        price = v_price,
        image_url = trim(coalesce(p_image_url, ''))
    where id = p_id;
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
begin
    perform public.assert_admin(p_admin_id);

    update public.products set is_active = coalesce(p_is_active, true) where id = p_id;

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
begin
    perform public.assert_admin(p_admin_id);

    if not exists (select 1 from public.products p where p.id = p_product_id) then
        raise exception 'Product not found.';
    end if;

    if p_quantity is null or p_quantity < 0 then
        raise exception 'Stock cannot be negative.';
    end if;

    insert into public.inventory (product_id, stock_quantity, updated_at)
    values (p_product_id, p_quantity, (extract(epoch from now()) * 1000)::bigint)
    on conflict (product_id) do update
        set stock_quantity = excluded.stock_quantity,
            updated_at = excluded.updated_at;
end;
$$;

grant execute on function public.list_products() to anon, authenticated;
grant execute on function public.create_product(text, text, text, text, text, text, numeric, text, integer) to anon, authenticated;
grant execute on function public.update_product(text, text, text, text, text, text, text, numeric, text) to anon, authenticated;
grant execute on function public.set_product_active(text, text, boolean) to anon, authenticated;
grant execute on function public.set_stock(text, text, integer) to anon, authenticated;

-- 8. Profile picture storage --------------------------------------------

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

-- 9. Product image storage -----------------------------------------------

insert into storage.buckets (id, name, public)
values ('product_images', 'product_images', true)
on conflict (id) do update set public = true;

drop policy if exists "Product images are publicly readable" on storage.objects;
create policy "Product images are publicly readable"
    on storage.objects for select
    to anon, authenticated
    using (bucket_id = 'product_images');

drop policy if exists "Product images can be uploaded" on storage.objects;
create policy "Product images can be uploaded"
    on storage.objects for insert
    to anon, authenticated
    with check (bucket_id = 'product_images');

drop policy if exists "Product images can be replaced" on storage.objects;
create policy "Product images can be replaced"
    on storage.objects for update
    to anon, authenticated
    using (bucket_id = 'product_images')
    with check (bucket_id = 'product_images');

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
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select i.id, i.invoice_number, i.title, i.amount, i.image_url, i.issued_at
    from public.invoices i
    where i.user_id = p_user_id
    order by i.issued_at desc, i.created_at desc;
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
    v_amount numeric := coalesce(p_amount, 0);
begin
    perform public.assert_admin(p_admin_id);

    if not exists (select 1 from public.users u where u.id = p_user_id) then
        raise exception 'Customer not found.';
    end if;

    if v_amount < 0 then
        raise exception 'Invoice amount cannot be negative.';
    end if;

    insert into public.invoices (
        user_id, invoice_number, title, amount, image_url, issued_at
    )
    values (
        p_user_id,
        trim(coalesce(p_invoice_number, '')),
        trim(coalesce(p_title, '')),
        v_amount,
        trim(coalesce(p_image_url, '')),
        coalesce(nullif(p_issued_at, 0), (extract(epoch from now()) * 1000)::bigint)
    );
end;
$$;

grant execute on function public.list_invoices(text) to anon, authenticated;
grant execute on function public.create_invoice(text, text, text, text, numeric, text, bigint) to anon, authenticated;

-- 11. Invoice image storage ------------------------------------------------

insert into storage.buckets (id, name, public)
values ('invoices', 'invoices', true)
on conflict (id) do update set public = true;

drop policy if exists "Invoice images are publicly readable" on storage.objects;
create policy "Invoice images are publicly readable"
    on storage.objects for select
    to anon, authenticated
    using (bucket_id = 'invoices');

drop policy if exists "Invoice images can be uploaded" on storage.objects;
create policy "Invoice images can be uploaded"
    on storage.objects for insert
    to anon, authenticated
    with check (bucket_id = 'invoices');

drop policy if exists "Invoice images can be replaced" on storage.objects;
create policy "Invoice images can be replaced"
    on storage.objects for update
    to anon, authenticated
    using (bucket_id = 'invoices')
    with check (bucket_id = 'invoices');

-- 12. Orders --------------------------------------------------------------
--
-- One row per customer order. Customers read only their own rows through
-- list_my_orders. Admins read a day's unfinished orders through
-- list_orders_for_admin and move them along, or attach the invoice image
-- (kept in the public `invoices` bucket), through admin-checked RPCs.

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
        'ORDER_RECEIVED',
        'PAYMENT_PENDING',
        'PACKING',
        'ON_DELIVERY_ROUTE',
        'DELIVERED',
        'COMPLETED'
    ));

create index if not exists orders_user_idx
    on public.orders (user_id, ordered_at desc);

create index if not exists orders_day_idx
    on public.orders (ordered_at desc, status);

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

create or replace function public.list_my_orders(p_user_id text)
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
    completed_at bigint
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select o.id, o.order_number, o.status, o.total, o.summary,
           o.delivery_zone, o.delivery_address, o.delivery_fee,
           o.invoice_url, o.bilty_url, o.ordered_at, o.completed_at
    from public.orders o
    where o.user_id = p_user_id
    order by o.ordered_at desc, o.id desc;
$$;

drop function if exists public.list_orders_for_admin(text, bigint, bigint);

create or replace function public.list_orders_for_admin(
    p_admin_id text,
    p_from bigint,
    p_to bigint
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
    completed_at bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_admin(p_admin_id);

    return query
        select o.id, o.order_number, o.status, o.total, o.summary,
               o.delivery_zone, o.delivery_address, o.delivery_fee,
               o.invoice_url, o.bilty_url, o.ordered_at, o.completed_at
        from public.orders o
        where o.ordered_at >= coalesce(p_from, 0)
          and o.ordered_at < coalesce(p_to, 0)
          and o.status <> 'COMPLETED'
        order by o.ordered_at asc, o.id asc;
end;
$$;

drop function if exists public.list_all_orders_for_admin(text, text);

-- Every order ever placed, newest first, for the admin order history. A blank
-- p_search returns everything; otherwise order number, summary, customer name
-- and phone number are matched.
create or replace function public.list_all_orders_for_admin(
    p_admin_id text,
    p_search text default ''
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
    customer_name text,
    customer_phone text
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_search text := '%' || lower(trim(coalesce(p_search, ''))) || '%';
begin
    perform public.assert_admin(p_admin_id);

    return query
        select o.id, o.order_number, o.status, o.total, o.summary,
               o.delivery_zone, o.delivery_address, o.delivery_fee,
               o.invoice_url, o.bilty_url, o.ordered_at, o.completed_at,
               coalesce(
                   nullif(trim(coalesce(u.company_name, '')), ''),
                   nullif(trim(coalesce(u.representative_name, '')), ''),
                   u.phone_number
               ) as customer_name,
               u.phone_number as customer_phone
        from public.orders o
        join public.users u on u.id = o.user_id
        where trim(coalesce(p_search, '')) = ''
           or lower(o.order_number) like v_search
           or lower(o.summary) like v_search
           or lower(coalesce(u.company_name, '')) like v_search
           or lower(coalesce(u.representative_name, '')) like v_search
           or lower(u.phone_number) like v_search
        order by o.ordered_at desc, o.id desc;
end;
$$;

-- Creates an order, its lines and its stock reservation as one transaction.
-- Inventory rows are locked with FOR UPDATE in product-id order (deterministic,
-- so concurrent checkouts cannot deadlock), stock is checked and decremented
-- before anything becomes visible, and the total is priced from the products
-- table rather than trusted from the client.
drop function if exists public.create_order(text, numeric, text, text);

drop function if exists public.place_order(text, jsonb, text, text, numeric);

create or replace function public.place_order(
    p_user_id text,
    p_items jsonb,
    p_delivery_zone text default '',
    p_delivery_address text default '',
    p_delivery_fee numeric default 0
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
    v_delivery_fee numeric := round(coalesce(p_delivery_fee, 0), 2);
    v_total numeric;
    v_summary text := '';
    v_item record;
    v_stock integer;
    v_requested integer;
begin
    if not exists (select 1 from public.users u where u.id = p_user_id) then
        raise exception 'Customer not found.';
    end if;

    if p_items is null
       or jsonb_typeof(p_items) <> 'array'
       or jsonb_array_length(p_items) = 0 then
        raise exception 'Your cart is empty.';
    end if;

    if v_delivery_fee < 0 then
        raise exception 'Delivery fee cannot be negative.';
    end if;

    -- Reject duplicate products and malformed quantities up front.
    if exists (
        select 1 from jsonb_array_elements(p_items) e
        group by (e ->> 'product_id')
        having count(*) > 1
    ) then
        raise exception 'Each product may appear only once in an order.';
    end if;

    if exists (
        select 1 from jsonb_array_elements(p_items) e
        where coalesce((e ->> 'quantity')::integer, 0) <= 0
    ) then
        raise exception 'Order quantities must be positive.';
    end if;

    v_requested := jsonb_array_length(p_items);

    if (
        select count(*) from public.products p
        where p.is_active
          and p.id in (select e ->> 'product_id' from jsonb_array_elements(p_items) e)
    ) <> v_requested then
        raise exception 'One or more products are no longer available.';
    end if;

    v_number := 'ORD-' || to_char(now(), 'YYYYMMDD') || '-' ||
                upper(substr(replace(v_id, '-', ''), 1, 6));

    -- The header exists while lines are written; the total and summary are set
    -- after the reservation loop below, all inside this same transaction.
    insert into public.orders (
        id, order_number, user_id, status, total, summary,
        delivery_zone, delivery_address, delivery_fee,
        ordered_at, updated_at
    )
    values (
        v_id,
        v_number,
        p_user_id,
        'ORDER_RECEIVED',
        0,
        '',
        trim(coalesce(p_delivery_zone, '')),
        trim(coalesce(p_delivery_address, '')),
        v_delivery_fee,
        v_now,
        v_now
    );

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
begin
    perform public.assert_admin(p_admin_id);

    if p_status = 'COMPLETED' then
        raise exception 'Only the customer can complete a delivered order.';
    end if;

    select o.status into v_current
      from public.orders o
     where o.id = p_order_id
       for update;

    if v_current is null then
        raise exception 'Order not found.';
    end if;

    -- Asking for payment is a side step: it may be applied to any order that
    -- is not delivered yet, and it comes back to the normal chain at PACKING.
    if p_status = 'PAYMENT_PENDING' then
        if v_current in ('DELIVERED', 'COMPLETED') then
            raise exception 'Payment cannot be requested after delivery.';
        end if;
        if v_current = 'PAYMENT_PENDING' then
            raise exception 'This order is already waiting for payment.';
        end if;

        update public.orders
           set status = 'PAYMENT_PENDING',
               updated_at = v_now
         where id = p_order_id;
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

    if p_status is distinct from v_next then
        raise exception 'Order status must move from % to %.', v_current, v_next;
    end if;

    update public.orders
       set status = v_next,
           updated_at = v_now
     where id = p_order_id;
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
begin
    update public.orders
       set status = 'COMPLETED',
           completed_at = v_now,
           updated_at = v_now
     where id = p_order_id
       and user_id = p_user_id
       and status = 'DELIVERED';

    if not found then
        raise exception 'Only your own delivered order can be completed.';
    end if;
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
begin
    if not exists (
        select 1 from public.orders o
        where o.id = p_order_id
          and (
              o.user_id = p_user_id
              or exists (
                  select 1 from public.users u
                  where u.id = p_user_id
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
        where oi.order_id = p_order_id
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
begin
    perform public.assert_admin(p_admin_id);

    update public.orders
       set invoice_url = trim(coalesce(p_invoice_url, '')),
           updated_at = (extract(epoch from now()) * 1000)::bigint
     where id = p_order_id;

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
begin
    perform public.assert_admin(p_admin_id);

    update public.orders
       set bilty_url = trim(coalesce(p_bilty_url, '')),
           updated_at = (extract(epoch from now()) * 1000)::bigint
     where id = p_order_id;

    if not found then
        raise exception 'Order not found.';
    end if;
end;
$$;

grant execute on function public.list_my_orders(text) to anon, authenticated;
grant execute on function public.list_orders_for_admin(text, bigint, bigint) to anon, authenticated;
grant execute on function public.list_all_orders_for_admin(text, text) to anon, authenticated;
grant execute on function public.list_order_items(text, text) to anon, authenticated;
grant execute on function public.place_order(text, jsonb, text, text, numeric) to anon, authenticated;
grant execute on function public.advance_order_status(text, text, text) to anon, authenticated;
grant execute on function public.complete_order(text, text) to anon, authenticated;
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
stable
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
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_lat double precision;
    v_lng double precision;
begin
    select u.location_latitude, u.location_longitude
      into v_lat, v_lng
      from public.users u
     where u.id = p_user_id;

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
           p.brand_id, b.name,
           p.category_id, c.name,
           p.grade_id, g.name,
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
    join public.brands b on b.id = p.brand_id
    join public.categories c on c.id = p.category_id
    join public.grades g on g.id = p.grade_id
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
    v_title text := trim(coalesce(p_title, ''));
    v_scope text := upper(trim(coalesce(p_scope, '')));
    v_type text := upper(trim(coalesce(p_discount_type, '')));
    v_value numeric := coalesce(p_discount_value, 0);
    v_starts bigint := coalesce(p_starts_at, 0);
    v_ends bigint := coalesce(p_ends_at, 0);
    v_deal_id text;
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

    if v_value <= 0 then
        raise exception 'Discount value must be greater than zero.';
    end if;

    if v_type = 'PERCENT' and v_value > 100 then
        raise exception 'Percent discount cannot be more than 100.';
    end if;

    if v_starts <= 0 or v_ends <= 0 then
        raise exception 'Choose a start date and an end date for the deal.';
    end if;

    if v_ends <= v_starts then
        raise exception 'The end date must be after the start date.';
    end if;

    if v_scope = 'PRODUCT' and coalesce(array_length(p_product_ids, 1), 0) = 0 then
        raise exception 'Choose at least one product for the deal.';
    end if;

    if v_scope = 'CATEGORY' and coalesce(array_length(p_category_ids, 1), 0) = 0 then
        raise exception 'Choose at least one category for the deal.';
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
        where coalesce(trim(pid), '') <> ''
          and exists (select 1 from public.products p where p.id = trim(pid))
        on conflict do nothing;
    else
        insert into public.deal_categories (deal_id, category_id)
        select distinct v_deal_id, trim(cid)
        from unnest(p_category_ids) as cid
        where coalesce(trim(cid), '') <> ''
          and exists (select 1 from public.categories c where c.id = trim(cid))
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
begin
    perform public.assert_admin(p_admin_id);

    update public.deals
       set is_active = coalesce(p_is_active, false)
     where id = p_id;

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
begin
    perform public.assert_admin(p_admin_id);

    -- Banners keep working after their deal is gone, just without a link.
    update public.promotional_banners
       set deal_id = ''
     where deal_id = p_id;

    delete from public.deals where id = p_id;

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
    v_deal_id text := trim(coalesce(p_deal_id, ''));
begin
    perform public.assert_admin(p_admin_id);

    if trim(coalesce(p_image_url, '')) = '' then
        raise exception 'Add a banner image.';
    end if;

    if v_deal_id <> '' and not exists (select 1 from public.deals d where d.id = v_deal_id) then
        raise exception 'Deal not found.';
    end if;

    insert into public.promotional_banners (
        title, subtitle, image_url, deal_id, is_active, sort_order
    )
    values (
        trim(coalesce(p_title, '')),
        trim(coalesce(p_subtitle, '')),
        trim(p_image_url),
        v_deal_id,
        coalesce(p_is_active, true),
        coalesce(p_sort_order, 0)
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
    v_deal_id text := trim(coalesce(p_deal_id, ''));
begin
    perform public.assert_admin(p_admin_id);

    if v_deal_id <> '' and not exists (select 1 from public.deals d where d.id = v_deal_id) then
        raise exception 'Deal not found.';
    end if;

    update public.promotional_banners
       set deal_id = v_deal_id
     where id = p_id;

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
begin
    perform public.assert_admin(p_admin_id);

    update public.promotional_banners
       set is_active = coalesce(p_is_active, false)
     where id = p_id;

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
begin
    perform public.assert_admin(p_admin_id);

    delete from public.promotional_banners where id = p_id;

    if not found then
        raise exception 'Banner not found.';
    end if;
end;
$$;

insert into storage.buckets (id, name, public)
values ('banners', 'banners', true)
on conflict (id) do update set public = true;

drop policy if exists "Banner images are publicly readable" on storage.objects;
create policy "Banner images are publicly readable"
    on storage.objects for select
    to anon, authenticated
    using (bucket_id = 'banners');

drop policy if exists "Banner images can be uploaded" on storage.objects;
create policy "Banner images can be uploaded"
    on storage.objects for insert
    to anon, authenticated
    with check (bucket_id = 'banners');

drop policy if exists "Banner images can be replaced" on storage.objects;
create policy "Banner images can be replaced"
    on storage.objects for update
    to anon, authenticated
    using (bucket_id = 'banners')
    with check (bucket_id = 'banners');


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
begin
    if not exists (
        select 1 from public.users u
        where u.id = p_admin_id and u.role = 'ADMIN' and u.account_status = 'ACTIVE'
    ) then
        raise exception 'Only an admin can start a password reset.';
    end if;

    if coalesce(trim(p_code), '') !~ '^[0-9]{6}$' then
        raise exception 'Reset code must be exactly 6 digits.';
    end if;

    select u.id into v_user_id from public.users u where u.phone_number = v_phone;
    if v_user_id is null then
        raise exception 'No account found for this phone number.';
    end if;

    -- A new code replaces any earlier unused one for this account.
    update public.password_resets r
    set used_at = v_now
    where r.user_id = v_user_id and r.used_at is null;

    insert into public.password_resets (user_id, code_hash, created_at, expires_at)
    values (v_user_id, crypt(trim(p_code), gen_salt('bf')), v_now, v_expires);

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
returns void
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_phone text := trim(coalesce(p_phone, ''));
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text;
    v_reset_id text;
begin
    if coalesce(trim(p_new_password), '') = '' then
        raise exception 'Please set a new password';
    end if;

    select u.id into v_user_id from public.users u where u.phone_number = v_phone;
    if v_user_id is null then
        raise exception 'No account found for this phone number.';
    end if;

    select r.id into v_reset_id
    from public.password_resets r
    where r.user_id = v_user_id
      and r.used_at is null
      and r.expires_at > v_now
      and r.code_hash = crypt(trim(coalesce(p_code, '')), r.code_hash)
    order by r.created_at desc
    limit 1;

    if v_reset_id is null then
        raise exception 'That reset code is invalid or has expired. Ask Shubham Power for a new code.';
    end if;

    -- Claim the code atomically so two simultaneous submits cannot both use it.
    update public.password_resets r
    set used_at = v_now
    where r.id = v_reset_id and r.used_at is null;

    if not found then
        raise exception 'That reset code is invalid or has expired. Ask Shubham Power for a new code.';
    end if;

    update public.users u
    set password_hash = crypt(trim(p_new_password), gen_salt('bf'))
    where u.id = v_user_id;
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
create unique index if not exists user_sessions_refresh_key on public.user_sessions (refresh_token_hash);

alter table public.user_sessions enable row level security;
revoke all on table public.user_sessions from anon, authenticated;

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
    refresh_expires_at bigint
)
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user public.users%rowtype;
    v_access text := encode(gen_random_bytes(32), 'hex');
    v_refresh text := encode(gen_random_bytes(32), 'hex');
begin
    select * into v_user
    from public.users u
    where u.phone_number = trim(coalesce(p_phone, ''))
      and u.password_hash <> ''
      and u.password_hash = crypt(coalesce(p_password, ''), u.password_hash);

    if v_user.id is null then
        raise exception 'Incorrect phone number or password.';
    end if;

    if coalesce(v_user.account_status, 'ACTIVE') <> 'ACTIVE' then
        raise exception 'This account is not active. Contact Shubham Power.';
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
        v_now + 30::bigint * 24 * 60 * 60 * 1000;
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
    v_access text := nullif(trim(coalesce(p_access_token, '')), '');
    v_access_hash text := encode(digest(trim(coalesce(p_access_token, '')), 'sha256'), 'hex');
    v_access_expires bigint;
begin
    select * into v_session
    from public.user_sessions s
    where s.revoked_at is null
      and (
        (coalesce(p_access_token, '') <> ''
            and s.access_token_hash = encode(digest(p_access_token, 'sha256'), 'hex')
            and s.access_expires_at > v_now)
        or
        (coalesce(p_refresh_token, '') <> ''
            and s.refresh_token_hash = encode(digest(p_refresh_token, 'sha256'), 'hex')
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

-- Logout: the session stops working immediately.
drop function if exists public.revoke_session(text);

create or replace function public.revoke_session(p_refresh_token text)
returns void
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
begin
    update public.user_sessions s
    set revoked_at = (extract(epoch from now()) * 1000)::bigint
    where s.revoked_at is null
      and s.refresh_token_hash = encode(digest(coalesce(p_refresh_token, ''), 'sha256'), 'hex');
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
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select u.representative_name, u.phone_number
    from public.users u
    where coalesce(trim(p_company), '') <> ''
      and lower(trim(u.company_name)) = lower(trim(p_company))
    order by nullif(trim(u.representative_name), ''), u.phone_number;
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
begin
    select u.company_name into v_company
    from public.users u
    where u.id = p_id;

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
    v_company text := trim(coalesce(p_company, ''));
    v_reason text := trim(coalesce(p_reason, ''));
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
begin
    perform public.assert_admin(p_admin_id);

    delete from public.company_blacklist b
    where b.company_key = lower(trim(coalesce(p_company, '')));
end;
$$;

grant execute on function public.list_company_members(text) to anon, authenticated;
grant execute on function public.company_blacklist_for_user(text) to anon, authenticated;
grant execute on function public.list_companies(text) to anon, authenticated;
grant execute on function public.blacklist_company(text, text, text) to anon, authenticated;
grant execute on function public.lift_company_blacklist(text, text) to anon, authenticated;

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

create index if not exists conversations_customer_idx on public.conversations (customer_id);
create index if not exists conversations_admin_idx on public.conversations (admin_id);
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
begin
    if not exists (select 1 from public.users u where u.id = p_user_id) then
        raise exception 'Sign in again to open your chats.';
    end if;

    return query
    select u.id,
           u.representative_name,
           u.phone_number,
           (select count(*)
            from public.messages m
            join public.conversations c on c.id = m.conversation_id
            where c.customer_id = p_user_id
              and c.admin_id = u.id
              and m.sender_id <> p_user_id
              and m.read_at = 0)
    from public.users u
    where u.role = 'ADMIN'
      and u.account_status = 'ACTIVE'
      and u.id <> p_user_id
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
begin
    if p_user_id = p_partner_id then
        raise exception 'You cannot chat with yourself.';
    end if;

    select u.role into v_caller_role
    from public.users u
    where u.id = p_user_id and u.account_status = 'ACTIVE';

    if v_caller_role is null then
        raise exception 'Sign in again to open your chats.';
    end if;

    select u.role into v_partner_role
    from public.users u
    where u.id = p_partner_id and u.account_status = 'ACTIVE';

    if v_partner_role is null then
        raise exception 'That account is not available for chat.';
    end if;

    if v_caller_role = 'ADMIN' then
        v_admin := p_user_id;
        v_customer := p_partner_id;
    else
        if v_partner_role <> 'ADMIN' then
            raise exception 'You can only message an admin.';
        end if;
        v_admin := p_partner_id;
        v_customer := p_user_id;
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

-- Every chat of the caller with the other person's name and the last line.
drop function if exists public.chat_conversations(text);
create or replace function public.chat_conversations(p_user_id text)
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
begin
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
      on p.id = case when c.customer_id = p_user_id then c.admin_id else c.customer_id end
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
          and ms.sender_id <> p_user_id
          and ms.read_at = 0
    ) u on true
    where c.customer_id = p_user_id or c.admin_id = p_user_id
    order by c.last_message_at desc;
end;
$$;

-- Messages of one chat. Only a participant may read them. read_at is 0
-- while the other person has not read the line yet.
drop function if exists public.list_messages(text, uuid);
drop function if exists public.chat_messages(text, uuid);
create or replace function public.chat_messages(p_user_id text, p_conversation_id uuid)
returns table (id uuid, sender_id text, body text, created_at bigint, read_at bigint)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
begin
    if not exists (
        select 1 from public.conversations c
        where c.id = p_conversation_id
          and (c.customer_id = p_user_id or c.admin_id = p_user_id)
    ) then
        raise exception 'This chat does not belong to you.';
    end if;

    return query
    select m.id, m.sender_id, m.body, m.created_at, m.read_at
    from public.messages m
    where m.conversation_id = p_conversation_id
    order by m.created_at;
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
    v_body text := trim(coalesce(p_body, ''));
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    if not exists (
        select 1 from public.conversations c
        where c.id = p_conversation_id
          and (c.customer_id = p_user_id or c.admin_id = p_user_id)
    ) then
        raise exception 'This chat does not belong to you.';
    end if;

    if v_body = '' then
        raise exception 'Type a message first.';
    end if;

    insert into public.messages (conversation_id, sender_id, body, created_at)
    values (p_conversation_id, p_user_id, v_body, v_now);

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

create or replace function public.list_messages(p_user_id text, p_conversation_id uuid)
returns table (id uuid, sender_id text, body text, created_at bigint, read_at bigint)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select * from public.chat_messages(p_user_id, p_conversation_id);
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
begin
    if not exists (
        select 1 from public.conversations c
        where c.id = p_conversation_id
          and (c.customer_id = p_user_id or c.admin_id = p_user_id)
    ) then
        raise exception 'This chat does not belong to you.';
    end if;

    update public.messages m
    set read_at = (extract(epoch from now()) * 1000)::bigint
    where m.conversation_id = p_conversation_id
      and m.sender_id <> p_user_id
      and m.read_at = 0;

    get diagnostics v_count = row_count;
    return v_count;
end;
$$;

-- Unread messages for the caller: in one chat when p_conversation_id is
-- given, otherwise in all of their chats together.
create or replace function public.unread_count(p_user_id text, p_conversation_id uuid default null)
returns bigint
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select count(*)
    from public.messages m
    join public.conversations c on c.id = m.conversation_id
    where m.read_at = 0
      and m.sender_id <> p_user_id
      and (c.customer_id = p_user_id or c.admin_id = p_user_id)
      and (p_conversation_id is null or m.conversation_id = p_conversation_id);
$$;

grant execute on function public.chat_admins(text) to anon, authenticated;
grant execute on function public.start_conversation(text, text) to anon, authenticated;
grant execute on function public.get_or_create_conversation(text, text) to anon, authenticated;
grant execute on function public.mark_messages_read(text, uuid) to anon, authenticated;
grant execute on function public.unread_count(text, uuid) to anon, authenticated;
grant execute on function public.list_messages(text, uuid) to anon, authenticated;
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
grant execute on function public.chat_conversations(text) to anon, authenticated;
grant execute on function public.chat_messages(text, uuid) to anon, authenticated;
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
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select coalesce(
        (select ps.qr_url from public.payment_settings ps where ps.setting_id),
        ''
    ) as qr_url;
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
    v_url text := trim(coalesce(p_qr_url, ''));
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
create or replace function public.list_notifications(p_user_id text)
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
begin
    if not exists (select 1 from public.users u where u.id = p_user_id) then
        raise exception 'Sign in again to see your notifications.';
    end if;

    return query
    select n.id, n.title, n.body, n.kind, n.order_id, n.conversation_id, n.is_read, n.created_at
    from public.notifications n
    where n.user_id = p_user_id
    order by n.created_at desc
    limit 100;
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
begin
    update public.notifications n
    set is_read = true
    where n.user_id = p_user_id
      and n.is_read = false
      and (p_notification_id is null or n.id = p_notification_id);

    get diagnostics v_count = row_count;
    return v_count;
end;
$$;

create or replace function public.unread_notification_count(p_user_id text)
returns bigint
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select count(*)
    from public.notifications n
    where n.user_id = p_user_id
      and n.is_read = false;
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
begin
    perform public.assert_admin(p_admin_id);

    if not exists (select 1 from public.users u where u.id = p_user_id) then
        raise exception 'That user does not exist.';
    end if;

    if trim(coalesce(p_title, '')) = '' and trim(coalesce(p_body, '')) = '' then
        raise exception 'Write a title or a message.';
    end if;

    insert into public.notifications (user_id, title, body, kind, order_id)
    values (
        p_user_id,
        trim(coalesce(p_title, '')),
        trim(coalesce(p_body, '')),
        upper(trim(coalesce(p_kind, 'GENERAL'))),
        trim(coalesce(p_order_id, ''))
    )
    returning id into v_id;

    return v_id;
end;
$$;

grant execute on function public.list_notifications(text) to anon, authenticated;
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
begin
    update public.notifications n
       set is_read = true
     where n.user_id = p_user_id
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
        when 'ORDER_RECEIVED' then 'Your order was received.'
        when 'PAYMENT_PENDING' then 'Payment is pending. Open the order to see the QR code.'
        when 'PACKING' then 'Your order is being packed.'
        when 'ON_DELIVERY_ROUTE' then 'Your order is on the way.'
        when 'DELIVERED' then 'Your order was delivered. Please confirm it.'
        when 'COMPLETED' then 'Your order is complete. Thank you.'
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

-- One notification for the other person each time a chat message arrives.
create or replace function public.notify_chat_message()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_recipient text;
    v_sender_name text;
    v_body text;
begin
    select case when c.customer_id = new.sender_id then c.admin_id else c.customer_id end
      into v_recipient
      from public.conversations c
     where c.id = new.conversation_id;

    if v_recipient is null or v_recipient = new.sender_id then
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

    insert into public.notifications (user_id, title, body, kind, conversation_id)
    values (
        v_recipient,
        'New message from ' || coalesce(v_sender_name, 'User'),
        v_body,
        'CHAT',
        new.conversation_id::text
    );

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
    v_token text := trim(coalesce(p_token, ''));
begin
    if not exists (select 1 from public.users u where u.id = p_user_id) then
        raise exception 'Sign in again to register this device.';
    end if;

    if v_platform not in ('ANDROID', 'IOS') then
        raise exception 'Unknown device platform.';
    end if;

    if v_token = '' then
        raise exception 'Missing device token.';
    end if;

    delete from public.device_tokens d
    where d.platform = v_platform
      and d.token = v_token
      and d.user_id <> p_user_id;

    insert into public.device_tokens (user_id, platform, token, updated_at)
    values (p_user_id, v_platform, v_token, (extract(epoch from now()) * 1000)::bigint)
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
begin
    delete from public.device_tokens d
    where d.user_id = p_user_id
      and d.token = trim(coalesce(p_token, ''));
end;
$$;

grant execute on function public.register_device_token(text, text, text) to anon, authenticated;
grant execute on function public.unregister_device_token(text, text) to anon, authenticated;
