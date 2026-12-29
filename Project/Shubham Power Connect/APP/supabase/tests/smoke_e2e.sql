-- End-to-end smoke test against the database API:
-- signup -> browse -> cart -> order -> status advance -> chat.
--
-- Runs as the same database role the app uses (anon), signs in for real and
-- sends the same session header the app sends, and rolls the whole transaction
-- back at the end.

begin;

-- 1. Signup: register two accounts, then promote one to ADMIN in SQL (the
--    documented bootstrap path) before switching to the client role.
select public.register_user('smoke_customer', '9800000401', 'secret123');
select public.register_user('smoke_admin', '9800000402', 'secret123');
update public.users set role = 'ADMIN' where id = 'smoke_admin';

-- Real app sessions, so the guards see a token exactly like in the app.
do $$
declare
    v_token text;
begin
    select access_token into v_token from public.issue_session('9800000401', 'secret123');
    if coalesce(v_token, '') = '' then
        raise exception 'SMOKE FAIL: customer login failed';
    end if;
    perform set_config('smoke.token_customer', v_token, true);

    select access_token into v_token from public.issue_session('9800000402', 'secret123');
    if coalesce(v_token, '') = '' then
        raise exception 'SMOKE FAIL: admin login failed';
    end if;
    perform set_config('smoke.token_admin', v_token, true);
end
$$;

create or replace function pg_temp.act_as(p_who text)
returns void
language plpgsql
as $$
begin
    perform set_config(
        'request.headers',
        jsonb_build_object(
            'x-app-access-token',
            current_setting('smoke.token_' || p_who)
        )::text,
        true
    );
end;
$$;

set local role anon;

do $$
declare
    v_admin text := 'smoke_admin';
    v_customer text := 'smoke_customer';
    v_phone text := '9800000401';
    v_brand text;
    v_category text;
    v_grade text;
    v_product text;
    v_deal_id text;
    v_stock_before integer;
    v_stock_after integer;
    v_conversation uuid;
    login record;
    q record;
    price record;
    placed record;
    line record;
    ord record;
    v_count integer;
    unread integer;
    chat record;
begin
    -- Signup/login check.
    select * into login from public.verify_login(v_phone, 'secret123');
    if login.id <> v_customer or login.role <> 'CUSTOMER' then
        raise exception 'SMOKE FAIL: customer login returned %', row_to_json(login);
    end if;
    raise notice 'SMOKE 1/6: signup + login (customer role=%)', login.role;

    perform pg_temp.act_as('customer');
    perform public.save_profile(
        v_customer, 'Smoke Tester', 'Smoke Traders', '123456789',
        'Kathmandu', '', 27.7172, 85.3240
    );

    -- 2. Browse: admin creates the catalog, customer reads it.
    perform pg_temp.act_as('admin');
    perform public.create_brand(v_admin, 'Smoke Brand', 'Nepal');
    select id into v_brand from public.list_brands() where name = 'Smoke Brand';
    perform public.create_category(v_admin, 'Smoke Category', false, null);
    select id into v_category from public.list_categories() where name = 'Smoke Category';
    perform public.create_grade(v_admin, 'Smoke Grade', false, null);
    select id into v_grade from public.list_grades() where name = 'Smoke Grade';
    perform public.create_product(
        v_admin, 'Smoke Motor Oil', 'For the smoke test',
        v_brand, v_category, v_grade, 500, '', 10
    );
    select id, stock_quantity into v_product, v_stock_before
      from public.list_products() where name = 'Smoke Motor Oil';
    if v_product is null then
        raise exception 'SMOKE FAIL: product not listed';
    end if;
    if v_stock_before <> 10 then
        raise exception 'SMOKE FAIL: expected initial stock 10, got %', v_stock_before;
    end if;

    -- A running 10% deal and a banner.
    perform public.create_deal(
        v_admin, 'Smoke Sale', 'PRODUCT', 'PERCENT', 10,
        (extract(epoch from now()) * 1000 - 1000)::bigint,
        (extract(epoch from now()) * 1000 + 600000)::bigint,
        array[v_product], array[]::text[]
    );
    select id into v_deal_id from public.list_active_deals() where title = 'Smoke Sale';
    if v_deal_id is null then
        raise exception 'SMOKE FAIL: active deal not listed';
    end if;
    perform public.create_banner(v_admin, 'Smoke Banner', '', 'https://example.test/banner.jpg', 0, true, v_deal_id);
    if not exists (select 1 from public.list_active_banners() where title = 'Smoke Banner') then
        raise exception 'SMOKE FAIL: banner not listed';
    end if;
    raise notice 'SMOKE 2/6: browse catalog, deal and banner';

    -- 3. Cart + quote: price the cart line with the deal and quote delivery.
    select * into price from public.get_product_price(v_product);
    if price.final_price <> 450 then
        raise exception 'SMOKE FAIL: expected deal price 450, got %', price.final_price;
    end if;
    perform pg_temp.act_as('customer');
    select * into q from public.quote_delivery_for_user(v_customer, null);
    if q.inside_valley is not true or q.delivery_fee <= 0 then
        raise exception 'SMOKE FAIL: delivery quote failed: %', row_to_json(q);
    end if;
    raise notice 'SMOKE 3/6: cart price=% delivery_fee=%', price.final_price, q.delivery_fee;

    -- 4. Order: place the order, stock must drop by 2.
    select * into placed from public.place_order(
        v_customer,
        jsonb_build_array(jsonb_build_object('product_id', v_product, 'quantity', 2)),
        'InsideValley',
        'Kathmandu',
        q.delivery_fee
    );
    if placed.status <> 'ORDER_RECEIVED' then
        raise exception 'SMOKE FAIL: new order status is %', placed.status;
    end if;
    if placed.total <> round(450 * 2 + q.delivery_fee, 2) then
        raise exception 'SMOKE FAIL: expected total %, got %', round(450 * 2 + q.delivery_fee, 2), placed.total;
    end if;
    select stock_quantity into v_stock_after
      from public.list_products() where id = v_product;
    if v_stock_after <> 8 then
        raise exception 'SMOKE FAIL: stock after order is %, expected 8', v_stock_after;
    end if;
    select * into line from public.list_order_items(v_customer, placed.id);
    if line.unit_price <> 450 or line.quantity <> 2 or line.line_total <> 900 then
        raise exception 'SMOKE FAIL: order line is wrong: %', row_to_json(line);
    end if;
    select * into ord from public.list_my_orders(v_customer) where id = placed.id;
    if ord.id is null then
        raise exception 'SMOKE FAIL: order missing from list_my_orders';
    end if;
    raise notice 'SMOKE 4/6: order % placed total=% stock 10->8', placed.order_number, placed.total;

    -- 5. Status advance: admin walks the chain, customer completes it.
    perform pg_temp.act_as('admin');
    perform public.advance_order_status(v_admin, placed.id, 'PACKING');
    perform public.advance_order_status(v_admin, placed.id, 'ON_DELIVERY_ROUTE');
    perform public.advance_order_status(v_admin, placed.id, 'DELIVERED');
    perform pg_temp.act_as('customer');
    select * into ord from public.list_my_orders(v_customer) where id = placed.id;
    if ord.status <> 'DELIVERED' then
        raise exception 'SMOKE FAIL: expected DELIVERED, got %', ord.status;
    end if;
    perform public.complete_order(v_customer, placed.id);
    select * into ord from public.list_my_orders(v_customer) where id = placed.id;
    if ord.status <> 'COMPLETED' then
        raise exception 'SMOKE FAIL: expected COMPLETED, got %', ord.status;
    end if;
    if ord.completed_at is null then
        raise exception 'SMOKE FAIL: completed_at was not set';
    end if;
    raise notice 'SMOKE 5/6: status advanced ORDER_RECEIVED -> PACKING -> ON_DELIVERY_ROUTE -> DELIVERED -> COMPLETED';

    -- 6. Chat: customer opens the chat, both send a line, admin reads it.
    select conversation_id into v_conversation
      from public.start_conversation(v_customer, v_admin);
    if v_conversation is null then
        raise exception 'SMOKE FAIL: no conversation was created';
    end if;
    perform public.send_message(v_customer, v_conversation, 'Hello, where is my order?');
    perform pg_sleep(0.01);
    perform pg_temp.act_as('admin');
    perform public.send_message(v_admin, v_conversation, 'It is on the way.');
    perform pg_temp.act_as('customer');
    select count(*) into v_count from public.list_messages(v_customer, v_conversation);
    if v_count <> 2 then
        raise exception 'SMOKE FAIL: expected 2 messages, got %', v_count;
    end if;
    perform pg_temp.act_as('admin');
    unread := public.mark_messages_read(v_admin, v_conversation);
    if unread <> 1 then
        raise exception 'SMOKE FAIL: admin should mark 1 unread message, got %', unread;
    end if;
    perform pg_temp.act_as('customer');
    select * into chat from public.chat_conversations(v_customer) limit 1;
    if chat.partner_id <> v_admin
       or chat.last_message not in ('Hello, where is my order?', 'It is on the way.')
       or chat.unread <> 1 then
        raise exception 'SMOKE FAIL: chat list is wrong: %', row_to_json(chat);
    end if;
    raise notice 'SMOKE 6/6: chat works (messages=2, unread marked=1, last=% )', chat.last_message;
end
$$;

rollback;
