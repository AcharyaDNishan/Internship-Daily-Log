-- Authenticated-request assertions.
--
-- PostgREST copies client headers into the `request.headers` setting, so these
-- tests set that same setting and switch to the `anon` role. They prove that
-- protected RPCs reject missing, expired, revoked and mismatched session
-- tokens, while a live token for the matching user works.
-- The script runs in a transaction that is rolled back.

begin;

insert into public.users (id, phone_number, role, password_hash)
values
    ('auth_customer', '9800000701', 'CUSTOMER', 'x'),
    ('auth_other', '9800000702', 'CUSTOMER', 'x'),
    ('auth_admin', '9800000703', 'ADMIN', 'x'),
    ('auth_expired', '9800000704', 'CUSTOMER', 'x'),
    ('auth_revoked', '9800000705', 'CUSTOMER', 'x')
on conflict (id) do nothing;

do $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_customer text := repeat('a', 64);
    v_other text := repeat('b', 64);
    v_admin text := repeat('c', 64);
    v_expired text := repeat('d', 64);
    v_revoked text := repeat('e', 64);
begin
    insert into public.user_sessions (
        user_id, access_token_hash, refresh_token_hash, created_at,
        access_expires_at, refresh_expires_at, revoked_at
    ) values
        ('auth_customer', encode(extensions.digest(v_customer, 'sha256'), 'hex'),
         encode(extensions.digest(repeat('1', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000, null),
        ('auth_other', encode(extensions.digest(v_other, 'sha256'), 'hex'),
         encode(extensions.digest(repeat('2', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000, null),
        ('auth_admin', encode(extensions.digest(v_admin, 'sha256'), 'hex'),
         encode(extensions.digest(repeat('3', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000, null),
        ('auth_expired', encode(extensions.digest(v_expired, 'sha256'), 'hex'),
         encode(extensions.digest(repeat('4', 64), 'sha256'), 'hex'),
         v_now - 7200000, v_now - 3600000, v_now + 864000000, null),
        ('auth_revoked', encode(extensions.digest(v_revoked, 'sha256'), 'hex'),
         encode(extensions.digest(repeat('5', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000, v_now - 1000);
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

-- 1. Internal session helpers cannot be called by clients -------------------

set local role anon;
select pg_temp.use_token(null);

select pg_temp.assert_denied(
    'select public.require_session_user()',
    '%permission denied%',
    'anon call require_session_user'
);
select pg_temp.assert_denied(
    'select public.assert_authenticated(''auth_customer'')',
    '%permission denied%',
    'anon call assert_authenticated'
);

-- A client role with no request header block is not trusted either.
select set_config('request.headers', '', true);
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_customer'')',
    '%sign in again%',
    'get_profile with no request headers as a client'
);
select pg_temp.use_token(null);

-- 2. Missing token is rejected ---------------------------------------------

select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_customer'')',
    '%sign in again%',
    'get_profile without a token'
);
select pg_temp.assert_denied(
    'select public.save_profile(''auth_customer'', ''Name'', '''', '''', '''', '''')',
    '%sign in again%',
    'save_profile without a token'
);
select pg_temp.assert_denied(
    'select * from public.get_payment_qr()',
    '%sign in again%',
    'get_payment_qr without a token'
);
select pg_temp.assert_denied(
    'select * from public.place_order(''auth_customer'', ''[{"product_id":"x","quantity":1}]''::jsonb)',
    '%sign in again%',
    'place_order without a token'
);

-- Public catalog reads still work without a session.
select public.list_products();
select public.list_active_deals();
select public.list_active_banners();

-- 3. A token cannot be used for another account or for an admin -------------

select pg_temp.use_token(repeat('a', 64));

select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_other'')',
    '%another account%',
    'customer token reading another profile'
);
select pg_temp.assert_denied(
    'select * from public.list_my_orders(''auth_other'')',
    '%another account%',
    'customer token listing another user''s orders'
);
select pg_temp.assert_denied(
    'select public.save_profile(''auth_other'', ''Name'', '''', '''', '''', '''')',
    '%another account%',
    'customer token saving another profile'
);
select pg_temp.assert_denied(
    'select public.create_brand(''auth_admin'', ''Forged'', ''Nepal'')',
    '%another account%',
    'customer token calling admin RPC as admin'
);
select pg_temp.assert_denied(
    'select public.create_brand(''auth_customer'', ''Forged'', ''Nepal'')',
    '%admin%',
    'customer token with own id on an admin RPC'
);

-- Admin-only business totals and order lists are denied to customers.
select pg_temp.assert_denied(
    'select * from public.list_companies(''auth_customer'')',
    '%admin%',
    'customer token reading company totals'
);
select pg_temp.assert_denied(
    'select * from public.list_orders_for_admin(''auth_customer'', 0, 9999999999999)',
    '%admin%',
    'customer token reading the admin order list'
);
select pg_temp.assert_denied(
    'select * from public.list_all_orders_for_admin(''auth_customer'', '''')',
    '%admin%',
    'customer token reading all orders'
);

-- The matching customer token works.
do $$
declare
    v_count integer;
begin
    select count(*) into v_count from public.get_profile('auth_customer');
    if v_count <> 1 then
        raise exception 'FAIL: customer token could not read its own profile';
    end if;
    raise notice 'PASS: customer token reads own profile';
end
$$;

-- 4. Admin token can perform admin actions ----------------------------------

select pg_temp.use_token(repeat('c', 64));

do $$
begin
    perform public.create_brand('auth_admin', 'Auth Brand', 'Nepal');
    if not exists (select 1 from public.list_brands() where name = 'Auth Brand') then
        raise exception 'FAIL: admin token could not create a brand';
    end if;
    perform public.list_companies('auth_admin');
    perform public.list_orders_for_admin('auth_admin', 0, 9999999999999);
    perform public.list_all_orders_for_admin('auth_admin', '');
    raise notice 'PASS: admin token performs admin action and reads admin totals';
end
$$;

-- 5. Expired, revoked and unknown tokens are rejected -----------------------

select pg_temp.use_token(repeat('d', 64));
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_expired'')',
    '%session has expired%',
    'expired access token'
);

select pg_temp.use_token(repeat('e', 64));
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_revoked'')',
    '%session has expired%',
    'revoked session token'
);

select pg_temp.use_token(repeat('f', 64));
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_customer'')',
    '%session has expired%',
    'unknown access token'
);

-- A malformed or over-long header token is treated as missing.
select pg_temp.use_token(repeat('a', 129));
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_customer'')',
    '%sign in again%',
    'over-long access token'
);

-- 6. Session expiry, logout and password reset revoke sessions ----------------

reset role;

insert into public.users (id, phone_number, role, password_hash)
values
    ('auth_logout', '9800000706', 'CUSTOMER',
     extensions.crypt('correct-password', extensions.gen_salt('bf'))),
    ('auth_reset', '9800000707', 'CUSTOMER',
     extensions.crypt('old-password', extensions.gen_salt('bf'))),
    ('auth_refresh', '9800000708', 'CUSTOMER', 'x')
on conflict (id) do nothing;

do $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    insert into public.user_sessions (
        user_id, access_token_hash, refresh_token_hash, created_at,
        access_expires_at, refresh_expires_at, revoked_at
    ) values
        -- Logout with the refresh token while the access header is also sent.
        ('auth_logout', encode(extensions.digest(repeat('g', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('h', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000, null),
        -- Logout with the access header only (blank refresh token).
        ('auth_logout', encode(extensions.digest(repeat('i', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('j', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000, null),
        -- A live session that must end when the password is reset.
        ('auth_reset', encode(extensions.digest(repeat('k', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('l', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000, null),
        -- Both tokens are expired; resume must reject the refresh token.
        ('auth_refresh', encode(extensions.digest(repeat('m', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('n', 64), 'sha256'), 'hex'),
         v_now - 7200000, v_now - 3600000, v_now - 1000, null);
end
$$;

set local role anon;

-- Logout with the refresh token revokes the session at once.
select pg_temp.use_token(repeat('g', 64));
select public.revoke_session(repeat('h', 64));

select pg_temp.use_token(repeat('g', 64));
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_logout'')',
    '%session has expired%',
    'access token after logout'
);

do $$
declare
    v_uid text;
begin
    begin
        select user_id into v_uid
        from public.resume_session(repeat('g', 64), repeat('h', 64));
        raise exception 'FAIL: refresh token after logout was allowed';
    exception when others then
        if sqlerrm not ilike '%session has expired%' then
            raise exception 'FAIL: refresh after logout raised unexpected error: %', sqlerrm;
        end if;
        raise notice 'PASS: logout revokes access and refresh tokens';
    end;
end
$$;

-- Logout also works from the access token header alone.
select pg_temp.use_token(repeat('i', 64));
select public.revoke_session('');

select pg_temp.use_token(repeat('i', 64));
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_logout'')',
    '%session has expired%',
    'access token after header-only logout'
);

-- An expired refresh token cannot start a new access token.
select pg_temp.use_token(null);
do $$
declare
    v_uid text;
begin
    begin
        select user_id into v_uid
        from public.resume_session(repeat('m', 64), repeat('n', 64));
        raise exception 'FAIL: expired refresh token was allowed';
    exception when others then
        if sqlerrm not ilike '%session has expired%' then
            raise exception 'FAIL: expired refresh raised unexpected error: %', sqlerrm;
        end if;
        raise notice 'PASS: expired refresh token rejected';
    end;
end
$$;

-- A password reset ends every live session of the account.
reset role;
insert into public.password_resets (user_id, code_hash, created_at, expires_at)
values (
    'auth_reset',
    extensions.crypt('123456', extensions.gen_salt('bf')),
    (extract(epoch from now()) * 1000)::bigint,
    (extract(epoch from now()) * 1000)::bigint + 900000
);
-- A second live code must stop working when the first one is used.
insert into public.password_resets (user_id, code_hash, created_at, expires_at)
values (
    'auth_reset',
    extensions.crypt('654321', extensions.gen_salt('bf')),
    (extract(epoch from now()) * 1000)::bigint,
    (extract(epoch from now()) * 1000)::bigint + 900000
);

set local role anon;
select pg_temp.use_token(null);

do $$
declare
    v_message text;
begin
    select error_message into v_message
    from public.reset_password_with_code('9800000707', '123456', 'new-password');
    if coalesce(v_message, '') <> '' then
        raise exception 'FAIL: password reset failed: %', v_message;
    end if;
    raise notice 'PASS: password reset accepted the valid code';
end
$$;

select pg_temp.use_token(repeat('k', 64));
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_reset'')',
    '%session has expired%',
    'old access token after password reset'
);

do $$
declare
    v_uid text;
begin
    begin
        select user_id into v_uid
        from public.resume_session(repeat('k', 64), repeat('l', 64));
        raise exception 'FAIL: refresh token after password reset was allowed';
    exception when others then
        if sqlerrm not ilike '%session has expired%' then
            raise exception 'FAIL: refresh after password reset raised unexpected error: %', sqlerrm;
        end if;
        raise notice 'PASS: password reset revokes live sessions';
    end;
end
$$;

reset role;

do $$
begin
    if exists (
        select 1 from public.password_resets
        where user_id = 'auth_reset' and used_at is null
    ) then
        raise exception 'FAIL: another reset code is still live after a reset';
    end if;
    raise notice 'PASS: a reset ends every other live code of the account';
end
$$;

-- 7. Removing or suspending an account cuts access at once -------------------
-- The trigger revokes live sessions on deactivation, and the guards reject a
-- token whose account is inactive or gone even before a revoke is recorded.

reset role;

insert into public.users (id, phone_number, role, password_hash)
values ('auth_removed', '9800000709', 'CUSTOMER', 'x')
on conflict (id) do nothing;

do $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    insert into public.user_sessions (
        user_id, access_token_hash, refresh_token_hash, created_at,
        access_expires_at, refresh_expires_at, revoked_at
    ) values (
        'auth_removed', encode(extensions.digest(repeat('o', 64), 'sha256'), 'hex'),
        encode(extensions.digest(repeat('p', 64), 'sha256'), 'hex'),
        v_now, v_now + 3600000, v_now + 864000000, null
    );
end
$$;

-- Suspending the account ends its live session and kills the refresh token.
update public.users set account_status = 'SUSPENDED' where id = 'auth_customer';

set local role anon;
select pg_temp.use_token(repeat('a', 64));
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_customer'')',
    '%session has expired%',
    'access token of a suspended account'
);
select pg_temp.assert_denied(
    'select user_id from public.resume_session(repeat(''a'', 64), repeat(''1'', 64))',
    '%session has expired%',
    'refresh token of a suspended account'
);

-- Making the account ACTIVE again must not revive the old tokens.
reset role;
do $$
begin
    if not exists (
        select 1 from public.user_sessions s
        where s.user_id = 'auth_customer'
          and s.revoked_at is not null
    ) then
        raise exception 'FAIL: suspending an account did not revoke its session';
    end if;
end
$$;
update public.users set account_status = 'ACTIVE' where id = 'auth_customer';
set local role anon;
select pg_temp.use_token(repeat('a', 64));
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_customer'')',
    '%session has expired%',
    'old access token after reactivation'
);
select pg_temp.assert_denied(
    'select user_id from public.resume_session(repeat(''a'', 64), repeat(''1'', 64))',
    '%session has expired%',
    'old refresh token after reactivation'
);

-- Deleting the user cascades to its sessions, so the token stops working.
reset role;
delete from public.users where id = 'auth_removed';

set local role anon;
select pg_temp.use_token(repeat('o', 64));
select pg_temp.assert_denied(
    'select * from public.get_profile(''auth_removed'')',
    '%session has expired%',
    'access token of a deleted user'
);
select pg_temp.assert_denied(
    'select user_id from public.resume_session(repeat(''o'', 64), repeat(''p'', 64))',
    '%session has expired%',
    'refresh token of a deleted user'
);

rollback;
