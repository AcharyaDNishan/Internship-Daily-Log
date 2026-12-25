-- Order idempotency assertions.
--
-- A retried place_order call with the same idempotency key returns the first
-- order and does not reserve stock again. The script runs in a transaction
-- that is rolled back.

begin;

insert into public.users (id, phone_number, role, password_hash)
values
    ('idem_customer', '9800000911', 'CUSTOMER', 'x'),
    ('idem_admin', '9800000912', 'ADMIN', 'x')
on conflict (id) do nothing;

insert into public.brands (id, name) values ('idem_brand', 'Idem Brand') on conflict (id) do nothing;
insert into public.categories (id, name) values ('idem_cat', 'Idem Category') on conflict (id) do nothing;
insert into public.grades (id, name) values ('idem_grade', 'Idem Grade') on conflict (id) do nothing;
insert into public.products (id, name, brand_id, category_id, grade_id, price)
values ('idem_product', 'Idem Product', 'idem_brand', 'idem_cat', 'idem_grade', 100)
on conflict (id) do nothing;
insert into public.inventory (product_id, stock_quantity) values ('idem_product', 10)
on conflict (product_id) do nothing;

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

do $$
declare
    v_first record;
    v_retry record;
    v_next record;
    v_stock integer;
    v_count integer;
    v_items jsonb := jsonb_build_array(
        jsonb_build_object('product_id', 'idem_product', 'quantity', 2)
    );
begin
    select * into v_first from public.place_order(
        'idem_customer', v_items, 'InsideValley', 'Kathmandu', 0, 'idem-key-0001'
    );
    select stock_quantity into v_stock from public.inventory where product_id = 'idem_product';
    if v_stock <> 8 then
        raise exception 'FAIL: expected stock 8 after first order, got %', v_stock;
    end if;

    -- The same key must return the same order and keep stock at 8.
    select * into v_retry from public.place_order(
        'idem_customer', v_items, 'InsideValley', 'Kathmandu', 0, 'idem-key-0001'
    );
    if v_retry.id <> v_first.id or v_retry.order_number <> v_first.order_number then
        raise exception 'FAIL: retry created a different order: % / %', v_retry.id, v_first.id;
    end if;
    select stock_quantity into v_stock from public.inventory where product_id = 'idem_product';
    if v_stock <> 8 then
        raise exception 'FAIL: retry reserved stock again (now %)', v_stock;
    end if;
    select count(*) into v_count from public.orders where user_id = 'idem_customer';
    if v_count <> 1 then
        raise exception 'FAIL: retry created a duplicate order (count=%)', v_count;
    end if;
    raise notice 'PASS: retry with the same idempotency key returns the first order';

    -- A new key is a new order and reserves stock once.
    select * into v_next from public.place_order(
        'idem_customer', v_items, 'InsideValley', 'Kathmandu', 0, 'idem-key-0002'
    );
    if v_next.id = v_first.id then
        raise exception 'FAIL: a new key returned the old order';
    end if;
    select count(*) into v_count from public.orders where user_id = 'idem_customer';
    if v_count <> 2 then
        raise exception 'FAIL: expected 2 orders after a new key, got %', v_count;
    end if;
    select stock_quantity into v_stock from public.inventory where product_id = 'idem_product';
    if v_stock <> 6 then
        raise exception 'FAIL: expected stock 6 after the second order, got %', v_stock;
    end if;
    raise notice 'PASS: a new idempotency key creates one new order';
end
$$;

-- The unique index also blocks a direct duplicate row for the same user.
select pg_temp.assert_denied(
    'insert into public.orders (id, order_number, user_id, idempotency_key) values (''idem_dup'', ''IDEM-DUP'', ''idem_customer'', ''idem-key-0001'')',
    '%unique%',
    'duplicate idempotency key is rejected by the unique index'
);

-- Malformed keys are rejected before any stock is touched.
select pg_temp.assert_denied(
    'select * from public.place_order(''idem_customer'', ''[{"product_id":"idem_product","quantity":1}]''::jsonb, ''InsideValley'', ''Kathmandu'', 0, ''bad'')',
    '%Invalid order request key%',
    'place_order rejects a short idempotency key'
);
select pg_temp.assert_denied(
    'select * from public.place_order(''idem_customer'', ''[{"product_id":"idem_product","quantity":1}]''::jsonb, ''InsideValley'', ''Kathmandu'', 0, ''bad key with spaces'')',
    '%Invalid order request key%',
    'place_order rejects an idempotency key with spaces'
);

rollback;
