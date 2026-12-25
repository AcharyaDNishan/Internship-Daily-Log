-- Payment flow assertions.
--
-- Covers idempotent payment submission, server-side amount checks, the payment
-- state machine, admin verification, failure and retry, refunds with stock
-- restore, signed webhook application (idempotent event ids and role guard),
-- and contact email validation. The script rolls back.

begin;

insert into public.users (id, phone_number, role, password_hash)
values
    ('pay_customer', '9800000951', 'CUSTOMER', 'x'),
    ('pay_other', '9800000952', 'CUSTOMER', 'x'),
    ('pay_admin', '9800000953', 'ADMIN', 'x')
on conflict (id) do nothing;

insert into public.brands (id, name) values ('pay_brand', 'Pay Brand') on conflict (id) do nothing;
insert into public.categories (id, name) values ('pay_cat', 'Pay Category') on conflict (id) do nothing;
insert into public.grades (id, name) values ('pay_grade', 'Pay Grade') on conflict (id) do nothing;
insert into public.products (id, name, brand_id, category_id, grade_id, price)
values ('pay_product', 'Pay Product', 'pay_brand', 'pay_cat', 'pay_grade', 250)
on conflict (id) do nothing;
insert into public.inventory (product_id, stock_quantity) values ('pay_product', 10)
on conflict (product_id) do nothing;

insert into public.orders (id, order_number, user_id, status, total)
values
    ('pay_order', 'PAY-ORDER-1', 'pay_customer', 'PAYMENT_PENDING', 500),
    ('pay_order2', 'PAY-ORDER-2', 'pay_customer', 'PAYMENT_PENDING', 300),
    ('pay_order3', 'PAY-ORDER-3', 'pay_customer', 'PAYMENT_PENDING', 500),
    ('pay_other_order', 'PAY-ORDER-4', 'pay_other', 'PAYMENT_PENDING', 250)
on conflict (id) do nothing;

insert into public.order_items (order_id, product_id, product_name, unit_price, quantity, line_total)
values
    ('pay_order', 'pay_product', 'Pay Product', 250, 2, 500),
    ('pay_order2', 'pay_product', 'Pay Product', 250, 1, 250)
on conflict (order_id, product_id) do nothing;

-- The two reserved lines moved stock from 10 to 7 before these orders wait for pay.
update public.inventory set stock_quantity = 7 where product_id = 'pay_product';

do $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    insert into public.user_sessions (
        user_id, access_token_hash, refresh_token_hash, created_at,
        access_expires_at, refresh_expires_at
    ) values
        ('pay_customer',
         encode(extensions.digest(repeat('s', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('t', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000),
        ('pay_other',
         encode(extensions.digest(repeat('u', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('v', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000),
        ('pay_admin',
         encode(extensions.digest(repeat('w', 64), 'sha256'), 'hex'),
         encode(extensions.digest(repeat('x', 64), 'sha256'), 'hex'),
         v_now, v_now + 3600000, v_now + 864000000);
end
$$;

-- Empty request.headers means a direct/trusted database session; a set value
-- with no token means a client caller with no session.
create or replace function pg_temp.use_token(token text)
returns void
language plpgsql
as $$
begin
    if token is null then
        perform set_config('request.headers', '', true);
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

-- 1. Customer submits payment twice with the same key -----------------------

set local role anon;
select pg_temp.use_token(repeat('s', 64));

do $$
declare
    v_first record;
    v_second record;
begin
    select * into v_first from public.submit_payment(
        'pay_customer', 'pay_order', 'pay-key-0001', 'BANK-TX-1', 'BANK_QR'
    );
    if v_first.payment_id is null or v_first.status <> 'PENDING' or v_first.amount <> 500 then
        raise exception 'FAIL: first payment was wrong: %', row_to_json(v_first);
    end if;
    perform set_config('test.pay_order_payment', v_first.payment_id::text, true);

    select * into v_second from public.submit_payment(
        'pay_customer', 'pay_order', 'pay-key-0001', 'BANK-TX-1', 'BANK_QR'
    );
    if v_second.payment_id <> v_first.payment_id then
        raise exception 'FAIL: retry created a second payment';
    end if;
    raise notice 'PASS: double submit with the same key returns one payment';
end
$$;

select pg_temp.assert_denied(
    'select * from public.submit_payment(''pay_customer'', ''pay_order'', ''pay-key-0002'', ''BANK-TX-2'', ''BANK_QR'')',
    '%already being checked%',
    'second pending payment for the same order is blocked'
);
select pg_temp.assert_denied(
    'select * from public.submit_payment(''pay_other'', ''pay_order'', ''pay-key-0003'', '''', ''BANK_QR'')',
    '%another account%',
    'another customer cannot pay for this order'
);
select pg_temp.assert_denied(
    'select * from public.submit_payment(''pay_customer'', ''pay_order'', ''short'', '''', ''BANK_QR'')',
    '%Invalid payment request key%',
    'short payment key is rejected'
);

reset role;
select pg_temp.use_token(null);
do $$
declare
    v_count integer;
begin
    select count(*) into v_count from public.payments where order_id = 'pay_order';
    if v_count <> 1 then
        raise exception 'FAIL: expected 1 payment after retry, got %', v_count;
    end if;
    raise notice 'PASS: retry created one payment row';
end
$$;

-- 2. Admin verifies, then retries verification safely ------------------------

set local role anon;
select pg_temp.use_token(repeat('s', 64));
select pg_temp.assert_denied(
    'select * from public.verify_payment(''pay_customer'', current_setting(''test.pay_order_payment'')::uuid, ''PROV-1'')',
    '%admin%',
    'customer cannot verify a payment'
);

select pg_temp.use_token(repeat('w', 64));
do $$
declare
    v_payment uuid := current_setting('test.pay_order_payment')::uuid;
    v_paid record;
    v_again record;
begin
    select * into v_paid from public.verify_payment('pay_admin', v_payment, 'PROV-1');
    if v_paid.status <> 'PAID' then
        raise exception 'FAIL: payment was not marked paid: %', v_paid.status;
    end if;
    select * into v_again from public.verify_payment('pay_admin', v_payment, 'PROV-1');
    if v_again.status <> 'PAID' then
        raise exception 'FAIL: repeated verify changed the status';
    end if;
    raise notice 'PASS: admin verifies a payment and repeated verify is harmless';
end
$$;

-- 3. Refund updates the order and restores stock once ------------------------

do $$
declare
    v_payment uuid := current_setting('test.pay_order_payment')::uuid;
    v_refunded record;
    v_again record;
begin
    select * into v_refunded from public.refund_payment('pay_admin', v_payment, 'REF-1');
    if v_refunded.status <> 'REFUNDED' then
        raise exception 'FAIL: refund did not finish: %', v_refunded.status;
    end if;
    select * into v_again from public.refund_payment('pay_admin', v_payment, 'REF-1');
    if v_again.status <> 'REFUNDED' then
        raise exception 'FAIL: repeated refund left status %', v_again.status;
    end if;
end
$$;

select pg_temp.assert_denied(
    'select * from public.verify_payment(''pay_admin'', current_setting(''test.pay_order_payment'')::uuid, ''PROV-1'')',
    '%cannot be confirmed%',
    'a refunded payment cannot be confirmed again'
);

reset role;
select pg_temp.use_token(null);
do $$
declare
    v_payment uuid := current_setting('test.pay_order_payment')::uuid;
    v_status text;
    v_stock integer;
    v_events integer;
begin
    select status into v_status from public.orders where id = 'pay_order';
    if v_status <> 'REFUNDED' then
        raise exception 'FAIL: order status after refund is %', v_status;
    end if;
    select stock_quantity into v_stock from public.inventory where product_id = 'pay_product';
    if v_stock <> 9 then
        raise exception 'FAIL: stock after refund is %, expected 9', v_stock;
    end if;
    select count(*) into v_events
    from public.payment_events
    where payment_id = v_payment and event_type = 'REFUNDED';
    if v_events <> 1 then
        raise exception 'FAIL: expected one REFUNDED event, got %', v_events;
    end if;
    raise notice 'PASS: refund closes the order and restores stock once';
end
$$;

-- 4. Failed payment can be retried with a new key ---------------------------

set local role anon;
select pg_temp.use_token(repeat('s', 64));
do $$
declare
    v_payment uuid;
    v_failed record;
    v_same_key record;
    v_retry record;
begin
    select payment_id into v_payment from public.submit_payment(
        'pay_customer', 'pay_order2', 'pay-key-0010', 'BANK-TX-3', 'BANK_QR'
    );
    perform pg_temp.use_token(repeat('w', 64));
    select * into v_failed from public.fail_payment('pay_admin', v_payment, 'Transfer not seen');
    if v_failed.status <> 'FAILED' then
        raise exception 'FAIL: payment was not failed: %', v_failed.status;
    end if;

    perform pg_temp.use_token(repeat('s', 64));
    -- Same key still returns the failed row; a fresh key starts a new attempt.
    select * into v_same_key from public.submit_payment(
        'pay_customer', 'pay_order2', 'pay-key-0010', 'BANK-TX-3', 'BANK_QR'
    );
    if v_same_key.payment_id <> v_payment or v_same_key.status <> 'FAILED' then
        raise exception 'FAIL: same key did not return the failed payment';
    end if;
    select * into v_retry from public.submit_payment(
        'pay_customer', 'pay_order2', 'pay-key-0011', 'BANK-TX-4', 'BANK_QR'
    );
    if v_retry.payment_id = v_payment or v_retry.status <> 'PENDING' then
        raise exception 'FAIL: retry did not create a new pending payment';
    end if;
    raise notice 'PASS: failed payment can be retried with a new idempotency key';
end
$$;

-- 5. Webhook application is service-role only, amount-checked and idempotent

reset role;
select pg_temp.use_token(null);
do $$
declare
    v_payment uuid;
begin
    select payment_id into v_payment from public.submit_payment(
        'pay_customer', 'pay_order3', 'pay-key-0020', 'BANK-TX-5', 'BANK_QR'
    );
    perform set_config('test.pay_order3_payment', v_payment::text, true);
end
$$;

set local role anon;
select pg_temp.assert_denied(
    'select * from public.apply_payment_webhook(''evt-denied-1'', ''payment.paid'', current_setting(''test.pay_order3_payment'')::uuid, ''PROV-3'', 500, ''NPR'', '''', '''')',
    '%permission denied%',
    'anonymous caller cannot apply a payment webhook'
);

reset role;
select pg_temp.use_token(null);
do $$
declare
    v_payment uuid := current_setting('test.pay_order3_payment')::uuid;
    v_first record;
    v_again record;
    v_count integer;
    v_refund record;
begin
    select * into v_first from public.apply_payment_webhook(
        'evt-paid-1', 'payment.paid', v_payment, 'PROV-3', 500, 'NPR', '', ''
    );
    if v_first.status <> 'PAID' then
        raise exception 'FAIL: webhook did not mark payment paid: %', v_first.status;
    end if;
    select * into v_again from public.apply_payment_webhook(
        'evt-paid-1', 'payment.paid', v_payment, 'PROV-3', 500, 'NPR', '', ''
    );
    if v_again.status <> 'PAID' then
        raise exception 'FAIL: repeated webhook changed the status';
    end if;
    select count(*) into v_count
    from public.payment_events
    where payment_id = v_payment and event_type = 'PAID';
    if v_count <> 1 then
        raise exception 'FAIL: repeated webhook added % PAID events', v_count;
    end if;
    raise notice 'PASS: webhook marks payment paid once per event ID';

    select * into v_refund from public.apply_payment_webhook(
        'evt-refund-1', 'payment.refunded', v_payment, 'PROV-3', 500, 'NPR', 'REF-WEB', ''
    );
    if v_refund.status <> 'REFUNDED' or v_refund.order_status <> 'REFUNDED' then
        raise exception 'FAIL: refund webhook left payment=% order=%', v_refund.status, v_refund.order_status;
    end if;
    raise notice 'PASS: refund webhook closes the order';
end
$$;

do $$
declare
    v_payment uuid := current_setting('test.pay_order3_payment')::uuid;
begin
    begin
        perform * from public.apply_payment_webhook(
            'evt-bad-amount', 'payment.paid', v_payment, 'PROV-3', 999, 'NPR', '', ''
        );
        raise exception 'FAIL: wrong webhook amount was accepted';
    exception when others then
        if sqlerrm ilike '%amount does not match%' then
            raise notice 'PASS: webhook amount mismatch is rejected';
        else
            raise;
        end if;
    end;
end
$$;

-- 6. Contact email validation ------------------------------------------------

set local role anon;
select pg_temp.use_token(repeat('s', 64));
select public.set_contact_email('pay_customer', 'Buyer@Example.com');
select pg_temp.assert_denied(
    'select public.set_contact_email(''pay_customer'', ''not an email'')',
    '%valid email address%',
    'bad email address is rejected'
);

reset role;
select pg_temp.use_token(null);
do $$
declare
    v_email text;
begin
    select email into v_email from public.users where id = 'pay_customer';
    if v_email <> 'buyer@example.com' then
        raise exception 'FAIL: email was not normalized: %', v_email;
    end if;
    raise notice 'PASS: contact email is validated and stored in lowercase';
end
$$;

rollback;
