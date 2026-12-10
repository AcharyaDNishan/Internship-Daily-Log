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
    -- Admins may advance up to DELIVERED; only the customer may complete it.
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

    for v_item in
        select p.id,
               p.name,
               p.price,
               (e ->> 'quantity')::integer as quantity
          from jsonb_array_elements(p_items) e
          join public.products p on p.id = e ->> 'product_id'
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

    v_next := case v_current
        when 'ORDER_RECEIVED' then 'PACKING'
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

-- 14. Promotional banners ------------------------------------------------
--
-- Banner slides shown on the home screen, each promoting a deal. Only rows
-- with is_active = true are read by customers through list_active_banners;
-- admins manage every row through the checked RPCs below. Images live in the
-- public `banners` bucket.

create table if not exists public.promotional_banners (
    id text primary key default gen_random_uuid()::text,
    title text not null default '',
    subtitle text not null default '',
    image_url text not null default '',
    is_active boolean not null default true,
    sort_order integer not null default 0,
    created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create index if not exists promotional_banners_active_idx
    on public.promotional_banners (is_active, sort_order, created_at desc);

alter table public.promotional_banners enable row level security;
revoke all on table public.promotional_banners from anon, authenticated;

create or replace function public.list_active_banners()
returns table (
    id text,
    title text,
    subtitle text,
    image_url text,
    sort_order integer
)
language sql
stable
security definer
set search_path = public, pg_temp
as $$
    select b.id, b.title, b.subtitle, b.image_url, b.sort_order
    from public.promotional_banners b
    where b.is_active
    order by b.sort_order asc, b.created_at desc;
$$;

create or replace function public.list_all_banners(p_admin_id text)
returns table (
    id text,
    title text,
    subtitle text,
    image_url text,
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
        select b.id, b.title, b.subtitle, b.image_url, b.is_active, b.sort_order, b.created_at
        from public.promotional_banners b
        order by b.sort_order asc, b.created_at desc;
end;
$$;

create or replace function public.create_banner(
    p_admin_id text,
    p_title text,
    p_subtitle text,
    p_image_url text,
    p_sort_order integer default 0,
    p_is_active boolean default true
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
    perform public.assert_admin(p_admin_id);

    if trim(coalesce(p_image_url, '')) = '' then
        raise exception 'Add a banner image.';
    end if;

    insert into public.promotional_banners (
        title, subtitle, image_url, is_active, sort_order
    )
    values (
        trim(coalesce(p_title, '')),
        trim(coalesce(p_subtitle, '')),
        trim(p_image_url),
        coalesce(p_is_active, true),
        coalesce(p_sort_order, 0)
    );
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

grant execute on function public.list_active_banners() to anon, authenticated;
grant execute on function public.list_all_banners(text) to anon, authenticated;
grant execute on function public.create_banner(text, text, text, text, integer, boolean) to anon, authenticated;
grant execute on function public.set_banner_active(text, text, boolean) to anon, authenticated;
grant execute on function public.delete_banner(text, text) to anon, authenticated;
