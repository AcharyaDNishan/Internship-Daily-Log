-- Account deletion assertions.
--
-- Deleting an account removes the user row and its orders, invoices, chats,
-- sessions and tokens. Only the signed-in owner may delete their account and
-- the last active admin cannot be removed. The script rolls back.

begin;

insert into public.users (id, phone_number, role, password_hash)
values
    ('del_customer', '9800000931', 'CUSTOMER', 'x'),
    ('del_other', '9800000932', 'CUSTOMER', 'x'),
    ('del_admin', '9800000933', 'ADMIN', 'x')
on conflict (id) do nothing;

insert into public.orders (id, order_number, user_id, status, total)
values
    ('del_order', 'DEL-ORDER-1', 'del_customer', 'ORDER_RECEIVED', 100),
    ('del_other_order', 'DEL-ORDER-2', 'del_other', 'ORDER_RECEIVED', 100)
on conflict (id) do nothing;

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

-- 1. A signed-in customer cannot delete another account ---------------------

set local role anon;
select pg_temp.use_token(repeat('o', 64));

select pg_temp.assert_denied(
    'select public.delete_account(''del_customer'')',
    '%another account%',
    'customer cannot delete another account'
);
select pg_temp.assert_denied(
    'select public.delete_account(''del_admin'')',
    '%another account%',
    'customer cannot delete an admin account'
);

-- 2. The owner can delete their own account ---------------------------------

select pg_temp.use_token(repeat('m', 64));
select public.delete_account('del_customer');

reset role;

do $$
declare
    v_count integer;
begin
    select count(*) into v_count from public.users where id = 'del_customer';
    if v_count <> 0 then
        raise exception 'FAIL: account row still exists after deletion';
    end if;

    select count(*) into v_count from public.orders where user_id = 'del_customer';
    if v_count <> 0 then
        raise exception 'FAIL: orders still exist after account deletion';
    end if;

    select count(*) into v_count from public.invoices where user_id = 'del_customer';
    if v_count <> 0 then
        raise exception 'FAIL: invoices still exist after account deletion';
    end if;

    select count(*) into v_count from public.user_sessions where user_id = 'del_customer';
    if v_count <> 0 then
        raise exception 'FAIL: sessions still exist after account deletion';
    end if;

    select count(*) into v_count from public.device_tokens where user_id = 'del_customer';
    if v_count <> 0 then
        raise exception 'FAIL: push tokens still exist after account deletion';
    end if;

    select count(*) into v_count from public.password_resets where user_id = 'del_customer';
    if v_count <> 0 then
        raise exception 'FAIL: password resets still exist after account deletion';
    end if;

    select count(*) into v_count
    from public.conversations
    where customer_id = 'del_customer' or admin_id = 'del_customer';
    if v_count <> 0 then
        raise exception 'FAIL: chats still exist after account deletion';
    end if;

    select count(*) into v_count from public.messages where sender_id = 'del_customer';
    if v_count <> 0 then
        raise exception 'FAIL: messages still exist after account deletion';
    end if;

    raise notice 'PASS: account deletion removes the user and its data';
end
$$;

-- 3. The last active admin cannot delete themselves -------------------------

set local role anon;
select pg_temp.use_token(repeat('q', 64));
select pg_temp.assert_denied(
    'select public.delete_account(''del_admin'')',
    '%last admin%',
    'last active admin cannot be deleted'
);

-- A sessionless client cannot delete any account.
select pg_temp.use_token(null);
select pg_temp.assert_denied(
    'select public.delete_account(''del_other'')',
    '%sign in again%',
    'delete_account requires a session'
);
reset role;

rollback;
