-- Account deletion assertions.
--
-- Deleting an account closes it: the row, orders, invoices, chats, messages and
-- payments stay on the server, and only the access stops. The user must type
-- the password, a stolen session alone cannot close the account, the last
-- active admin cannot be closed and the closed account cannot log in again.
-- The script rolls back.

begin;

insert into public.users (id, phone_number, role, password_hash)
values
    ('del_customer', '9800000931', 'CUSTOMER', extensions.crypt('Pa55word1', extensions.gen_salt('bf'))),
    ('del_other', '9800000932', 'CUSTOMER', extensions.crypt('Pa55word2', extensions.gen_salt('bf'))),
    ('del_admin', '9800000933', 'ADMIN', extensions.crypt('Pa55word3', extensions.gen_salt('bf')))
on conflict (id) do nothing;

insert into public.orders (id, order_number, user_id, status, total)
values
    ('del_order', 'DEL-ORDER-1', 'del_customer', 'COMPLETED', 100),
    ('del_other_order', 'DEL-ORDER-2', 'del_other', 'ORDER_RECEIVED', 100)
on conflict (id) do nothing;

insert into public.payments (order_id, user_id, idempotency_key, amount, status)
values ('del_order', 'del_customer', 'del-pay-1', 100, 'PAID')
on conflict (order_id, idempotency_key) do nothing;

insert into public.invoices (id, user_id, invoice_number, title, amount)
values ('del_invoice', 'del_customer', 'INV-1', 'Invoice', 100)
on conflict (id) do nothing;

insert into public.company_blacklist (company_key, company_name, reason)
values ('del company', 'Del Company', 'Test')
on conflict (company_key) do nothing;

do $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_conversation uuid;
begin
    insert into public.user_sessions (
        user_id, access_token_hash, refresh_token_hash, created_at,
        access_expires_at, refresh_expires_at
    ) values
        ('del_customer',
         encode(extensions.digest(repeat('m', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('n', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000),
        ('del_other',
         encode(extensions.digest(repeat('o', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('p', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000),
        ('del_admin',
         encode(extensions.digest(repeat('q', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('r', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000);

    insert into public.device_tokens (user_id, platform, token)
    values ('del_customer', 'ANDROID', 'device-token-1');
    insert into public.password_resets (id, user_id, code_hash, expires_at)
    values ('del_reset', 'del_customer', 'hash', v_now + 600000);

    select id into v_conversation
    from public.conversations
    where customer_id = 'del_customer' and admin_id = 'del_admin';
    if v_conversation is null then
        insert into public.conversations (customer_id, admin_id)
        values ('del_customer', 'del_admin')
        returning id into v_conversation;
    end if;
    insert into public.messages (conversation_id, sender_id, body)
    values (v_conversation, 'del_customer', 'Hello');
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

-- 1. A signed-in customer cannot close another account ----------------------

set local role anon;
select pg_temp.use_token(repeat('o', 64));

select pg_temp.assert_denied(
    'select public.delete_account(''del_customer'', ''Pa55word1'')',
    '%another account%',
    'customer cannot close another account'
);
select pg_temp.assert_denied(
    'select public.delete_account(''del_admin'', ''Pa55word3'')',
    '%another account%',
    'customer cannot close an admin account'
);

-- 2. The password must be right ---------------------------------------------

select pg_temp.use_token(repeat('m', 64));

select pg_temp.assert_denied(
    'select public.delete_account(''del_customer'', ''WrongPass1'')',
    '%wrong password%',
    'delete_account rejects a wrong password'
);
select pg_temp.assert_denied(
    'select public.delete_account(''del_customer'', '''')',
    '%wrong password%',
    'delete_account rejects an empty password'
);

reset role;

do $$
begin
    if (select account_status from public.users where id = 'del_customer') <> 'ACTIVE' then
        raise exception 'FAIL: a wrong password changed the account status';
    end if;
    raise notice 'PASS: a wrong password leaves the account open';
end
$$;

-- 3. The owner closes their own account -------------------------------------

set local role anon;
select pg_temp.use_token(repeat('m', 64));
select public.delete_account('del_customer', 'Pa55word1');

reset role;

do $$
declare
    v_count integer;
    v_status text;
begin
    select account_status into v_status from public.users where id = 'del_customer';
    if v_status is distinct from 'DELETED' then
        raise exception 'FAIL: account status after deletion is %', coalesce(v_status, 'missing');
    end if;

    select count(*) into v_count from public.orders where user_id = 'del_customer';
    if v_count <> 1 then
        raise exception 'FAIL: the order of the closed account was removed';
    end if;

    select count(*) into v_count from public.invoices where user_id = 'del_customer';
    if v_count <> 1 then
        raise exception 'FAIL: the invoice of the closed account was removed';
    end if;

    select count(*) into v_count from public.payments where user_id = 'del_customer';
    if v_count <> 1 then
        raise exception 'FAIL: the payment of the closed account was removed';
    end if;

    select count(*) into v_count
    from public.user_sessions
    where user_id = 'del_customer' and revoked_at is null;
    if v_count <> 0 then
        raise exception 'FAIL: a session of the closed account is still live';
    end if;

    select count(*) into v_count from public.device_tokens where user_id = 'del_customer';
    if v_count <> 0 then
        raise exception 'FAIL: push tokens of the closed account still exist';
    end if;

    select count(*) into v_count from public.password_resets where user_id = 'del_customer';
    if v_count <> 0 then
        raise exception 'FAIL: reset codes of the closed account still exist';
    end if;

    select count(*) into v_count
    from public.conversations
    where customer_id = 'del_customer' or admin_id = 'del_customer';
    if v_count < 1 then
        raise exception 'FAIL: the chat of the closed account was removed';
    end if;

    select count(*) into v_count from public.messages where sender_id = 'del_customer';
    if v_count < 1 then
        raise exception 'FAIL: the messages of the closed account were removed';
    end if;

    raise notice 'PASS: closing an account keeps its records and stops the access';
end
$$;

-- 4. The closed account cannot be used again --------------------------------

set local role anon;

select pg_temp.use_token(repeat('m', 64));
select pg_temp.assert_denied(
    'select * from public.get_profile(''del_customer'')',
    '%session has expired%',
    'old access token after closing the account'
);

select pg_temp.use_token(null);

do $$
declare
    v_error text;
begin
    select error_message into v_error
    from public.issue_session('9800000931', 'Pa55word1');
    if coalesce(v_error, '') not ilike '%not active%' then
        raise exception 'FAIL: a closed account could log in (message: %)', coalesce(v_error, 'none');
    end if;
    raise notice 'PASS: a closed account cannot log in';
end
$$;

-- 5. The last active admin cannot close themselves --------------------------

select pg_temp.use_token(repeat('q', 64));
select pg_temp.assert_denied(
    'select public.delete_account(''del_admin'', ''Pa55word3'')',
    '%last admin%',
    'last active admin cannot be closed'
);

-- A sessionless client cannot close any account.
select pg_temp.use_token(null);
select pg_temp.assert_denied(
    'select public.delete_account(''del_other'', ''Pa55word2'')',
    '%sign in again%',
    'delete_account requires a session'
);
reset role;

rollback;
