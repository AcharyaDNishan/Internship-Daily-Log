-- Storage security assertions.
--
-- Every bucket is private. Uploads and downloads are checked against the
-- caller's live app session, so a customer can write only their own profile
-- folder and only admins may change catalog, banner and invoice pictures.
-- The script runs in a transaction that is rolled back.

begin;

insert into public.users (id, phone_number, role, password_hash)
values
    ('storage_customer', '9800000801', 'CUSTOMER', 'x'),
    ('storage_other', '9800000802', 'CUSTOMER', 'x'),
    ('storage_admin', '9800000803', 'ADMIN', 'x')
on conflict (id) do nothing;

insert into public.orders (id, order_number, user_id, status)
values
    ('storage_order', 'STORAGE-ORDER-1', 'storage_customer', 'ORDER_RECEIVED'),
    ('storage_other_order', 'STORAGE-ORDER-2', 'storage_other', 'ORDER_RECEIVED')
on conflict (id) do nothing;

do $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    insert into public.user_sessions (
        user_id, access_token_hash, refresh_token_hash, created_at,
        access_expires_at, refresh_expires_at, revoked_at
    ) values
        ('storage_customer',
         encode(extensions.digest(repeat('g', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('h', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000, null),
        ('storage_other',
         encode(extensions.digest(repeat('i', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('j', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000, null),
        ('storage_admin',
         encode(extensions.digest(repeat('k', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('l', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000, null);
end
$$;

create or replace function pg_temp.use_token(token text)
returns void
language plpgsql
as $$
begin
    if token is null then
        perform set_config('request.headers', '{}', true);
    else
        perform set_config(
            'request.headers',
            jsonb_build_object('x-app-access-token', token)::text,
            true
        );
    end if;
end;
$$;

create or replace function pg_temp.assert_denied(sql text, pattern text, label text)
returns void
language plpgsql
as $$
begin
    begin
        execute sql;
    exception when others then
        if sqlerrm ilike pattern then
            raise notice 'PASS: % (%)', label, sqlerrm;
            return;
        end if;
        raise exception 'FAIL: % raised an unexpected error: %', label, sqlerrm;
    end;
    raise exception 'FAIL: % was allowed', label;
end;
$$;

-- 1. Every bucket is private -------------------------------------------------

do $$
declare
    v_public integer;
begin
    select count(*) into v_public
    from storage.buckets
    where id in ('profile_pictures', 'product_images', 'invoices', 'banners')
      and public;

    if v_public <> 0 then
        raise exception 'FAIL: % storage bucket(s) are still public', v_public;
    end if;
    raise notice 'PASS: all storage buckets are private';
end
$$;

-- 2. Anonymous callers cannot upload ----------------------------------------

set local role anon;
select pg_temp.use_token(null);

select pg_temp.assert_denied(
    'insert into storage.objects (bucket_id, name) values (''profile_pictures'', ''storage_customer/a.jpg'')',
    '%row-level security%',
    'upload without a session is blocked'
);

-- 3. A customer may write only their own profile folder ---------------------

select pg_temp.use_token(repeat('g', 64));

insert into storage.objects (bucket_id, name)
values ('profile_pictures', 'storage_customer/a.jpg');

select pg_temp.assert_denied(
    'insert into storage.objects (bucket_id, name) values (''profile_pictures'', ''storage_other/a.jpg'')',
    '%row-level security%',
    'customer cannot upload into another profile folder'
);
select pg_temp.assert_denied(
    'insert into storage.objects (bucket_id, name) values (''product_images'', ''prod.jpg'')',
    '%row-level security%',
    'customer cannot upload product images'
);
select pg_temp.assert_denied(
    'insert into storage.objects (bucket_id, name) values (''banners'', ''banner.jpg'')',
    '%row-level security%',
    'customer cannot upload banner images'
);
select pg_temp.assert_denied(
    'insert into storage.objects (bucket_id, name) values (''invoices'', ''shop/qr.jpg'')',
    '%row-level security%',
    'customer cannot upload invoice images'
);

-- The other customer can write their own folder.
select pg_temp.use_token(repeat('i', 64));
insert into storage.objects (bucket_id, name)
values ('profile_pictures', 'storage_other/a.jpg');

-- 4. Admins may upload catalog, banner and invoice pictures -----------------

select pg_temp.use_token(repeat('k', 64));
insert into storage.objects (bucket_id, name)
values
    ('product_images', 'prod.jpg'),
    ('banners', 'banner.jpg'),
    ('invoices', 'shop/qr.jpg'),
    ('invoices', 'orders/storage_order_invoice.jpg'),
    ('invoices', 'orders/storage_other_order_bilty.jpg');

select pg_temp.assert_denied(
    'insert into storage.objects (bucket_id, name) values (''profile_pictures'', ''storage_other/a.jpg'')',
    '%row-level security%',
    'admin cannot upload into another user''s profile folder'
);

-- 5. Reads follow the same rules --------------------------------------------

-- A customer sees their own profile picture, not another customer's.
select pg_temp.use_token(repeat('g', 64));

do $$
declare
    v_count integer;
begin
    select count(*) into v_count
    from storage.objects
    where bucket_id = 'profile_pictures' and name = 'storage_customer/a.jpg';
    if v_count <> 1 then
        raise exception 'FAIL: customer cannot read their own profile picture';
    end if;

    select count(*) into v_count
    from storage.objects
    where bucket_id = 'profile_pictures' and name = 'storage_other/a.jpg';
    if v_count <> 0 then
        raise exception 'FAIL: customer can read another profile picture';
    end if;

    select count(*) into v_count
    from storage.objects
    where bucket_id = 'product_images' and name = 'prod.jpg';
    if v_count <> 1 then
        raise exception 'FAIL: signed-in customer cannot read a product image';
    end if;

    select count(*) into v_count
    from storage.objects
    where bucket_id = 'invoices' and name = 'orders/storage_order_invoice.jpg';
    if v_count <> 1 then
        raise exception 'FAIL: customer cannot read their own invoice image';
    end if;

    select count(*) into v_count
    from storage.objects
    where bucket_id = 'invoices' and name = 'orders/storage_other_order_bilty.jpg';
    if v_count <> 0 then
        raise exception 'FAIL: customer can read another order''s invoice image';
    end if;

    select count(*) into v_count
    from storage.objects
    where bucket_id = 'invoices' and name = 'shop/qr.jpg';
    if v_count <> 1 then
        raise exception 'FAIL: signed-in customer cannot read the shop QR image';
    end if;
    raise notice 'PASS: storage reads respect owner, admin and shop-wide rules';
end
$$;

-- An admin sees both profile pictures.
select pg_temp.use_token(repeat('k', 64));
do $$
declare
    v_count integer;
begin
    select count(*) into v_count
    from storage.objects
    where bucket_id = 'profile_pictures';
    if v_count <> 2 then
        raise exception 'FAIL: admin expected 2 profile pictures, got %', v_count;
    end if;
    raise notice 'PASS: admin can read every profile picture';
end
$$;

-- A caller with no session sees nothing at all.
select pg_temp.use_token(null);
do $$
declare
    v_count integer;
begin
    select count(*) into v_count from storage.objects;
    if v_count <> 0 then
        raise exception 'FAIL: anonymous caller can see % storage object(s)', v_count;
    end if;
    raise notice 'PASS: anonymous caller cannot list storage objects';
end
$$;

reset role;

-- Every bucket also caps the upload size and the file type on the server, so a
-- client that skips the app cannot upload a huge file or another file type.
do $$
declare
    r record;
    v_buckets integer := 0;
begin
    for r in select id, file_size_limit, allowed_mime_types from storage.buckets loop
        v_buckets := v_buckets + 1;
        if coalesce(r.file_size_limit, 0) <= 0 then
            raise exception 'FAIL: bucket % has no file size limit', r.id;
        end if;
        if coalesce(array_length(r.allowed_mime_types, 1), 0) = 0 then
            raise exception 'FAIL: bucket % has no allowed file types', r.id;
        end if;
    end loop;
    if v_buckets < 4 then
        raise exception 'FAIL: expected 4 buckets, found %', v_buckets;
    end if;
    raise notice 'PASS: every bucket limits upload size and file type';
end
$$;

rollback;
