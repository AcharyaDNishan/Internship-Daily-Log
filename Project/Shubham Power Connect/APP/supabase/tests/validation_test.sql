-- Input-validation assertions.
--
-- Public RPCs and the helper guards reject bad formats, missing values,
-- control characters and out-of-range numbers before any write or lookup.
-- The script runs in a transaction that is rolled back.

begin;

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

-- 1. Internal validation helpers cannot be called by clients ---------------

set local role anon;

select pg_temp.assert_denied(
    'select public.valid_text(''x'', 10, ''Name'')',
    '%permission denied%',
    'anon call valid_text'
);
select pg_temp.assert_denied(
    'select public.valid_phone(''9800000601'')',
    '%permission denied%',
    'anon call valid_phone'
);
select pg_temp.assert_denied(
    'select public.valid_password(''secret123'', 8)',
    '%permission denied%',
    'anon call valid_password'
);
select pg_temp.assert_denied(
    'select public.valid_amount(10, ''Price'')',
    '%permission denied%',
    'anon call valid_amount'
);

reset role;

-- 2. Account inputs ---------------------------------------------------------

select pg_temp.assert_denied(
    'select public.register_user(''val_user'', ''123'', ''secret123'')',
    '%valid phone number%',
    'register_user rejects a short phone number'
);
select pg_temp.assert_denied(
    'select public.register_user(''val_user'', ''9800000601'', ''short'')',
    '%at least 8 characters%',
    'register_user rejects a short password'
);
select pg_temp.assert_denied(
    'select public.register_user(''bad id!'', ''9800000601'', ''secret123'')',
    '%invalid user ID%',
    'register_user rejects an invalid user id'
);
select pg_temp.assert_denied(
    'select public.register_user(''val_user'', ''9800000601'', repeat(''a'', 73))',
    '%too long%',
    'register_user rejects a password longer than 72 bytes'
);
select pg_temp.assert_denied(
    'select public.verify_login(''123'', ''wrong'')',
    '%valid phone number%',
    'verify_login rejects a short phone number'
);
select pg_temp.assert_denied(
    'select public.issue_session(''9800000601'', repeat(''a'', 73))',
    '%too long%',
    'issue_session rejects an over-long password'
);
select pg_temp.assert_denied(
    'select public.reset_password_with_code(''9800000601'', ''12ab56'', ''secret123'')',
    '%6 digits%',
    'reset_password_with_code rejects a non-digit code'
);
select pg_temp.assert_denied(
    'select public.reset_password_with_code(''9800000601'', ''123456'', ''short'')',
    '%at least 8 characters%',
    'reset_password_with_code rejects a short password'
);

-- Duplicate accounts are prevented by unique phone identity, not raw text.

do $$
declare
    v_id text;
    v_phone text;
    v_count integer;
begin
    select r.id, r.phone_number into v_id, v_phone
    from public.register_user('dup_phone_one', '9812345678', 'secret123') r;
    if v_id <> 'dup_phone_one' or v_phone <> '+9779812345678' then
        raise exception 'FAIL: register_user did not store the normalized phone: % / %', v_id, v_phone;
    end if;
    raise notice 'PASS: register_user stores one normalized phone identity';

    -- Every common input format must find the same account.
    select count(*) into v_count
    from public.verify_login('09812345678', 'secret123') r
    where r.id = 'dup_phone_one';
    if v_count <> 1 then
        raise exception 'FAIL: verify_login did not match the normalized phone identity';
    end if;
    raise notice 'PASS: verify_login accepts alternate formats for the same phone';

    select count(*) into v_count
    from public.issue_session('+9779812345678', 'secret123') r
    where r.user_id = 'dup_phone_one';
    if v_count <> 1 then
        raise exception 'FAIL: issue_session did not match the normalized phone identity';
    end if;
    raise notice 'PASS: issue_session accepts alternate formats for the same phone';

    -- Direct table writes cannot bypass the unique phone identity constraint.
    begin
        insert into public.users (id, phone_number, role, password_hash)
        values ('dup_phone_direct', '09812345678', 'CUSTOMER', 'x');
        raise exception 'FAIL: direct insert bypassed the unique phone identity constraint';
    exception when unique_violation then
        raise notice 'PASS: unique phone identity constraint blocks a direct duplicate insert';
    end;
end $$;

select pg_temp.assert_denied(
    'select public.register_user(''dup_phone_two'', ''+9779812345678'', ''secret123'')',
    '%Could not create this account%',
    'register_user rejects a duplicate phone in +977 format'
);
select pg_temp.assert_denied(
    'select public.register_user(''dup_phone_three'', ''9779812345678'', ''secret123'')',
    '%Could not create this account%',
    'register_user rejects a duplicate phone with a 977 prefix'
);
select pg_temp.assert_denied(
    'select public.register_user(''dup_phone_four'', ''09812345678'', ''secret123'')',
    '%Could not create this account%',
    'register_user rejects a duplicate phone in 09 format'
);

-- Password reset must give the same reply for an unknown phone and a wrong code,
-- so the public RPC cannot be used to list registered phone numbers.
do $$
declare
    v_unknown text;
    v_wrong text;
begin
    select error_message into v_unknown
    from public.reset_password_with_code('9800000699', '123456', 'secret123');
    select error_message into v_wrong
    from public.reset_password_with_code('9812345678', '000000', 'secret123');
    if v_unknown is distinct from v_wrong then
        raise exception 'FAIL: reset reply reveals whether the phone is registered: % / %', v_unknown, v_wrong;
    end if;
    if v_unknown not ilike '%invalid or has expired%' then
        raise exception 'FAIL: reset reply is not the generic invalid-code message: %', v_unknown;
    end if;
    raise notice 'PASS: reset reply does not reveal whether the phone is registered';
end $$;

-- 3. Profile inputs ---------------------------------------------------------

insert into public.users (id, phone_number, role, password_hash)
values
    ('validation_admin', '9800000501', 'ADMIN', 'x'),
    ('validation_customer', '9800000502', 'CUSTOMER', 'x')
on conflict (id) do nothing;

select pg_temp.assert_denied(
    'select public.save_profile(''validation_customer'', repeat(''a'', 121), '''', '''', '''', '''')',
    '%too long%',
    'save_profile rejects a long name'
);
select pg_temp.assert_denied(
    'select public.save_profile(''validation_customer'', ''Name 123'', '''', '''', '''', '''')',
    '%must not contain numbers%',
    'save_profile rejects a name with numbers'
);
select pg_temp.assert_denied(
    'select public.save_profile(''validation_customer'', ''Name'', '''', '''', '''', ''javascript:alert(1)'')',
    '%valid profile picture URL%',
    'save_profile rejects a non-http image URL'
);
select pg_temp.assert_denied(
    'select public.save_profile(''validation_customer'', ''Name'', '''', '''', '''', '''', 95, 85)',
    '%valid delivery location%',
    'save_profile rejects an out-of-range latitude'
);
select pg_temp.assert_denied(
    'select public.save_profile(''validation_customer'', ''Name'', '''', '''', ''Bad'' || chr(1), '''')',
    '%invalid characters%',
    'save_profile rejects control characters'
);

-- 4. Catalog, deal, banner and invoice inputs -------------------------------

select pg_temp.assert_denied(
    'select public.create_brand(''validation_admin'', repeat(''a'', 101), ''Nepal'')',
    '%too long%',
    'create_brand rejects a long name'
);
select pg_temp.assert_denied(
    'select public.create_category(''validation_admin'', repeat(''a'', 101), false, null)',
    '%too long%',
    'create_category rejects a long name'
);
select pg_temp.assert_denied(
    'select public.create_grade(''validation_admin'', repeat(''a'', 101), false, null)',
    '%too long%',
    'create_grade rejects a long name'
);
select pg_temp.assert_denied(
    'select public.create_product(''validation_admin'', ''P'', '''', ''brand'', ''cat'', ''grade'', 10, ''ftp://bad'')',
    '%product image URL%',
    'create_product rejects a non-http image URL'
);

-- A real catalog row for the remaining checks.
insert into public.brands (id, name) values ('val_brand', 'Val Brand') on conflict (id) do nothing;
insert into public.categories (id, name) values ('val_cat', 'Val Category') on conflict (id) do nothing;
insert into public.grades (id, name) values ('val_grade', 'Val Grade') on conflict (id) do nothing;
insert into public.products (id, name, brand_id, category_id, grade_id, price)
values ('val_product', 'Val Product', 'val_brand', 'val_cat', 'val_grade', 100)
on conflict (id) do nothing;

-- A blank brand, category or grade is allowed and stored as null, so an
-- imported row with empty cells still saves.
select public.create_product(
    'validation_admin', 'Blank Brand Product', '', null, null, null, 12.5, '', 4
);
do $$
declare
    v_brand_id text;
    v_row record;
begin
    select p.brand_id into v_brand_id
      from public.products p
     where p.name = 'Blank Brand Product';
    if v_brand_id is not null then
        raise exception 'FAIL: create_product stored a blank brand as %', quote_nullable(v_brand_id);
    end if;

    select * into v_row
      from public.list_products() lp
     where lp.name = 'Blank Brand Product';
    if not found then
        raise exception 'FAIL: list_products does not show the blank-brand product';
    end if;
    if v_row.brand_id is distinct from '' or v_row.brand_name is distinct from ''
       or v_row.category_id is distinct from '' or v_row.grade_id is distinct from ''
       or v_row.stock_quantity is distinct from 4 then
        raise exception 'FAIL: list_products does not show blanks for the blank-brand product';
    end if;
    raise notice 'PASS: create_product allows a blank brand, category and grade';
end $$;
insert into public.inventory (product_id, stock_quantity) values ('val_product', 10)
on conflict (product_id) do nothing;

select pg_temp.assert_denied(
    'select public.create_product(''validation_admin'', ''P'', '''', ''val_brand'', ''val_cat'', ''val_grade'', 10000000000, '''', 1)',
    '%between 0 and%',
    'create_product rejects an over-range price'
);
select pg_temp.assert_denied(
    'select public.create_product(''validation_admin'', ''P'', '''', ''val_brand'', ''val_cat'', ''val_grade'', 10, '''', 1000001)',
    '%between 0 and 1000000%',
    'create_product rejects an over-range stock quantity'
);
select pg_temp.assert_denied(
    'select public.set_stock(''validation_admin'', ''val_product'', 1000001)',
    '%between 0 and 1000000%',
    'set_stock rejects an over-range quantity'
);
select pg_temp.assert_denied(
    'select public.create_invoice(''validation_admin'', ''validation_customer'', ''INV-1'', ''Bill'', 10, ''https://example.test/i.jpg'', 99999999999999)',
    '%valid invoice date%',
    'create_invoice rejects an out-of-range date'
);
select pg_temp.assert_denied(
    'select public.create_deal(''validation_admin'', ''Bad deal'', ''PRODUCT'', ''PERCENT'', 10, 1000, 2000, array[''missing_product''])',
    '%product not found%',
    'create_deal rejects an unknown product id'
);
select pg_temp.assert_denied(
    'select public.create_deal(''validation_admin'', ''Bad deal'', ''CATEGORY'', ''PERCENT'', 10, 1000, 2000, array[]::text[], array[''missing_category''])',
    '%category not found%',
    'create_deal rejects an unknown category id'
);
select pg_temp.assert_denied(
    'select public.create_banner(''validation_admin'', ''B'', '''', ''javascript:alert(1)'')',
    '%banner image URL%',
    'create_banner rejects a non-http image URL'
);

-- Optimistic concurrency: a stale version is rejected; the current one saves.
select public.update_brand('validation_admin', 'val_brand', 'Val Brand 2', 'Nepal', 1);
select pg_temp.assert_denied(
    'select public.update_brand(''validation_admin'', ''val_brand'', ''Stale'', ''Nepal'', 1)',
    '%changed by another person%',
    'update_brand rejects a stale version'
);
select public.update_product(
    'validation_admin', 'val_product', 'Val Product 2', '',
    'val_brand', 'val_cat', 'val_grade', 120, '', 1
);
select pg_temp.assert_denied(
    'select public.update_product(''validation_admin'', ''val_product'', ''Stale'', '''', ''val_brand'', ''val_cat'', ''val_grade'', 10, '''', 1)',
    '%changed by another person%',
    'update_product rejects a stale version'
);
-- The settings row is shared, so its version is not reset by this test.
-- Read the saved version, save with it, then reuse it as a stale version.
do $$
declare
    v_start integer;
begin
    select version into v_start
      from public.delivery_settings
     where setting_id = 'default';

    perform public.update_delivery_settings(
        'validation_admin', 50, 25, 27.69017327651295, 85.27912908697715,
        '[[27.6,85.2],[27.8,85.4],[27.6,85.4]]'::jsonb, v_start
    );

    begin
        perform public.update_delivery_settings(
            'validation_admin', 50, 25, 27.69017327651295, 85.27912908697715,
            '[[27.6,85.2],[27.8,85.4],[27.6,85.4]]'::jsonb, v_start
        );
        raise exception 'FAIL: update_delivery_settings was allowed with a stale version';
    exception when others then
        if sqlerrm ilike '%changed by another person%' then
            raise notice 'PASS: update_delivery_settings rejects a stale version (%)', sqlerrm;
        else
            raise exception 'FAIL: update_delivery_settings raised an unexpected error: %', sqlerrm;
        end if;
    end;

    if (select version from public.delivery_settings where setting_id = 'default')
       <> v_start + 1 then
        raise exception 'FAIL: update_delivery_settings did not increase the version';
    end if;
    raise notice 'PASS: update_delivery_settings version increases on save';
end $$;
do $$
begin
    if (select version from public.brands where id = 'val_brand') <> 2 then
        raise exception 'FAIL: update_brand did not increase the version';
    end if;
    if (select version from public.products where id = 'val_product') <> 2 then
        raise exception 'FAIL: update_product did not increase the version';
    end if;
    raise notice 'PASS: optimistic concurrency versions increase on save';
end $$;

-- 5. Order, chat, notification and device inputs ---------------------------

select pg_temp.assert_denied(
    'select * from public.place_order(''validation_customer'', ''[{"product_id":"val_product","quantity":"2"}]''::jsonb, ''InsideValley'', ''Kathmandu'', 10)',
    '%whole numbers%',
    'place_order rejects a string quantity'
);
select pg_temp.assert_denied(
    'select * from public.place_order(''validation_customer'', ''[{"product_id":"val_product","quantity":2.5}]''::jsonb, ''InsideValley'', ''Kathmandu'', 10)',
    '%whole numbers%',
    'place_order rejects a decimal quantity'
);
select pg_temp.assert_denied(
    'select * from public.place_order(''validation_customer'', ''[{"product_id":"val_product","quantity":0}]''::jsonb, ''InsideValley'', ''Kathmandu'', 10)',
    '%whole numbers%',
    'place_order rejects a zero quantity'
);
select pg_temp.assert_denied(
    'select * from public.place_order(''validation_customer'', ''["bad"]''::jsonb, ''InsideValley'', ''Kathmandu'', 10)',
    '%invalid product%',
    'place_order rejects a non-object item'
);
select pg_temp.assert_denied(
    'select * from public.place_order(''validation_customer'', ''[{"product_id":"val_product","quantity":1}]''::jsonb, ''Moon'', ''Kathmandu'', 10)',
    '%delivery zone%',
    'place_order rejects an unknown delivery zone'
);
select pg_temp.assert_denied(
    'select * from public.place_order(''validation_customer'', ''[{"product_id":"val_product","quantity":1}]''::jsonb, ''InsideValley'', ''Kathmandu'', -1)',
    '%between 0 and%',
    'place_order rejects a negative delivery fee'
);
select pg_temp.assert_denied(
    'select public.advance_order_status(''validation_admin'', ''missing_order'', ''TELEPORTED'')',
    '%unknown order status%',
    'advance_order_status rejects an unknown status'
);

do $$
declare
    v_conversation uuid;
begin
    select conversation_id into v_conversation
      from public.start_conversation('validation_customer', 'validation_admin');
    perform set_config('app.val_conversation', v_conversation::text, true);
end
$$;

select pg_temp.assert_denied(
    'select public.send_chat_message(''validation_customer'', current_setting(''app.val_conversation'')::uuid, repeat(''a'', 2001))',
    '%too long%',
    'send_chat_message rejects an over-long message'
);
select pg_temp.assert_denied(
    'select public.send_notification(''validation_admin'', ''validation_customer'', ''Hi'', ''Body'', ''bad kind!'')',
    '%invalid notification kind%',
    'send_notification rejects an invalid kind'
);
select pg_temp.assert_denied(
    'select public.send_notification(''validation_admin'', ''validation_customer'', repeat(''a'', 121), ''Body'')',
    '%too long%',
    'send_notification rejects a long title'
);
select pg_temp.assert_denied(
    'select public.register_device_token(''validation_customer'', ''ANDROID'', ''bad token with spaces'')',
    '%invalid device token%',
    'register_device_token rejects spaces in a token'
);

rollback;
