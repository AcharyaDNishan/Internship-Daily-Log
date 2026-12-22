-- Server-side deal pricing assertions. Runs in a transaction that is rolled back.

begin;

create or replace function pg_temp.assertEquals(actual text, expected text, label text)
returns void language plpgsql as $$
begin
    if actual is distinct from expected then
        raise exception 'FAIL: %: expected %, got %', label, expected, actual;
    end if;
    raise notice 'PASS: %', label;
end
$$;

insert into public.users (id, phone_number, role, password_hash)
values ('deal_admin', '9800000301', 'ADMIN', 'x')
on conflict (id) do nothing;

select public.create_brand('deal_admin', 'Deal Brand', 'Nepal');
select public.create_category('deal_admin', 'Deal Category', false, null);
select public.create_grade('deal_admin', 'Deal Grade', false, null);

select public.create_product(
    'deal_admin',
    'Deal Product',
    '',
    (select id from public.brands where name = 'Deal Brand'),
    (select id from public.categories where name = 'Deal Category'),
    (select id from public.grades where name = 'Deal Grade'),
    1000,
    '',
    20
);

do $$
declare
    v_product text;
    v_category text;
    v_deal text;
    price record;
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
begin
    select id into v_product from public.products where name = 'Deal Product';
    select id into v_category from public.categories where name = 'Deal Category';

    -- No deal yet: final price equals base price.
    select * into price from public.get_product_price(v_product);
    if price.final_price <> 1000 or price.deal_id <> '' then
        raise exception 'FAIL: no-deal price is wrong: %', row_to_json(price);
    end if;

    -- 20% off.
    perform public.create_deal('deal_admin', 'Twenty', 'PRODUCT', 'PERCENT', 20, v_now - 1000, v_now + 60000, array[v_product]);
    select * into price from public.get_product_price(v_product);
    if price.final_price <> 800 or price.deal_title <> 'Twenty' then
        raise exception 'FAIL: percent deal price is wrong: %', row_to_json(price);
    end if;

    -- Best deal wins: a flat Rs 300 off gives 700, lower than 800.
    select id into v_deal from public.deals where title = 'Twenty';
    perform public.create_deal('deal_admin', 'Flat', 'PRODUCT', 'FLAT', 300, v_now - 1000, v_now + 60000, array[v_product]);
    select * into price from public.get_product_price(v_product);
    if price.final_price <> 700 or price.deal_title <> 'Flat' then
        raise exception 'FAIL: best deal should be Flat at 700: %', row_to_json(price);
    end if;

    -- An expired deal is ignored.
    perform public.create_deal('deal_admin', 'Expired', 'PRODUCT', 'PERCENT', 90, v_now - 60000, v_now - 1000, array[v_product]);
    select * into price from public.get_product_price(v_product);
    if price.final_price <> 700 then
        raise exception 'FAIL: expired deal changed the price: %', row_to_json(price);
    end if;

    -- A category deal applies to every product in the category.
    perform public.create_deal('deal_admin', 'Category', 'CATEGORY', 'PERCENT', 10, v_now - 1000, v_now + 60000, array[]::text[], array[v_category]);
    select * into price from public.get_product_price(v_product);
    -- 10% off is 900, so the flat 700 deal still wins.
    if price.final_price <> 700 then
        raise exception 'FAIL: weaker category deal should not win: %', row_to_json(price);
    end if;

    -- Disabling the two best deals exposes the category deal.
    perform public.set_deal_active('deal_admin', (select id from public.deals where title = 'Twenty'), false);
    perform public.set_deal_active('deal_admin', (select id from public.deals where title = 'Flat'), false);
    select * into price from public.get_product_price(v_product);
    if price.final_price <> 900 or price.deal_title <> 'Category' then
        raise exception 'FAIL: category deal should price at 900: %', row_to_json(price);
    end if;

    -- A huge flat discount never drops below zero.
    perform public.create_deal('deal_admin', 'Free', 'PRODUCT', 'FLAT', 5000, v_now - 1000, v_now + 60000, array[v_product]);
    select * into price from public.get_product_price(v_product);
    if price.final_price <> 0 or price.deal_title <> 'Free' then
        raise exception 'FAIL: flat discount should clamp to zero: %', row_to_json(price);
    end if;

    raise notice 'PASS: deal pricing rules';
end
$$;

-- place_order must use the same server-side deal price.
do $$
declare
    v_product text;
    v_customer text;
    placed record;
    line record;
begin
    insert into public.users (id, phone_number, role, password_hash)
    values ('deal_customer', '9800000302', 'CUSTOMER', 'x')
    on conflict (id) do nothing;
    select id into v_customer from public.users where id = 'deal_customer';
    select id into v_product from public.products where name = 'Deal Product';

    -- The "Free" deal makes this line cost 0.
    select * into placed from public.place_order(
        v_customer,
        jsonb_build_array(jsonb_build_object('product_id', v_product, 'quantity', 2)),
        'InsideValley',
        'Kathmandu',
        25
    );
    if placed.total <> 25 then
        raise exception 'FAIL: order total should be 0 items + 25 delivery, got %', placed.total;
    end if;
    select * into line from public.list_order_items(v_customer, placed.id);
    if line.unit_price <> 0 or line.line_total <> 0 then
        raise exception 'FAIL: order line should use the deal price 0: %', row_to_json(line);
    end if;
    raise notice 'PASS: place_order uses the deal price';
end
$$;

rollback;
