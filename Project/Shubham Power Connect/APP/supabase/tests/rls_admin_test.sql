-- RLS and admin-guard assertions.
--
-- Every admin RPC checks the supplied id against an ACTIVE ADMIN row, and every
-- table is closed to anon/authenticated. These assertions prove that a
-- non-admin cannot perform an admin action. The script runs in a transaction
-- that is rolled back, so it leaves no rows behind.

begin;

insert into public.users (id, phone_number, role, password_hash)
values
    ('rls_customer', '9800000101', 'CUSTOMER', 'x'),
    ('rls_other', '9800000103', 'CUSTOMER', 'x'),
    ('rls_admin', '9800000102', 'ADMIN', 'x')
on conflict (id) do nothing;

-- A product and a deal so update/activate/delete calls have a real row id to
-- target; the role check must reject the caller before any row is touched.
insert into public.brands (id, name) values ('rls_brand', 'RLS Brand') on conflict (id) do nothing;
insert into public.categories (id, name) values ('rls_cat', 'RLS Category') on conflict (id) do nothing;
insert into public.grades (id, name) values ('rls_grade', 'RLS Grade') on conflict (id) do nothing;
insert into public.products (id, name, brand_id, category_id, grade_id, price)
values ('rls_product', 'RLS Product', 'rls_brand', 'rls_cat', 'rls_grade', 100)
on conflict (id) do nothing;
insert into public.inventory (product_id, stock_quantity) values ('rls_product', 10)
on conflict (product_id) do nothing;
insert into public.deals (id, title) values ('rls_deal', 'RLS Deal') on conflict (id) do nothing;
insert into public.promotional_banners (id, title, image_url) values ('rls_banner', 'RLS Banner', 'https://example.test/b.jpg')
on conflict (id) do nothing;
insert into public.orders (id, order_number, user_id, status)
values
    ('rls_order', 'RLS-ORDER-1', 'rls_customer', 'ORDER_RECEIVED'),
    ('rls_other_order', 'RLS-ORDER-2', 'rls_other', 'ORDER_RECEIVED')
on conflict (id) do nothing;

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

-- 1. A CUSTOMER id cannot call any admin RPC ------------------------------

do $$
declare
    acts text[] := array[
        'select public.create_brand(''rls_customer'', ''Forged'', ''Nepal'')',
        'select public.update_brand(''rls_customer'', ''rls_brand'', ''Forged'', ''Nepal'', 1)',
        'select public.set_brand_active(''rls_customer'', ''rls_brand'', false)',
        'select public.create_category(''rls_customer'', ''Forged'', false, null)',
        'select public.update_category(''rls_customer'', ''rls_cat'', ''Forged'', false, null, 1)',
        'select public.set_category_active(''rls_customer'', ''rls_cat'', false)',
        'select public.create_grade(''rls_customer'', ''Forged'', false, null)',
        'select public.update_grade(''rls_customer'', ''rls_grade'', ''Forged'', false, null, 1)',
        'select public.set_grade_active(''rls_customer'', ''rls_grade'', false)',
        'select public.create_product(''rls_customer'', ''Forged'', '''', ''rls_brand'', ''rls_cat'', ''rls_grade'', 10, '''', 1)',
        'select public.update_product(''rls_customer'', ''rls_product'', ''Forged'', '''', ''rls_brand'', ''rls_cat'', ''rls_grade'', 10, '''', 1)',
        'select public.set_product_active(''rls_customer'', ''rls_product'', false)',
        'select public.set_stock(''rls_customer'', ''rls_product'', 0)',
        'select public.create_invoice(''rls_customer'', ''rls_customer'', ''INV-1'', ''Forged'', 100, '''', null)',
        'select public.list_all_deals(''rls_customer'')',
        'select public.create_deal(''rls_customer'', ''Forged'', ''PRODUCT'', ''PERCENT'', 50, 0, 9999999999999)',
        'select public.set_deal_active(''rls_customer'', ''rls_deal'', false)',
        'select public.delete_deal(''rls_customer'', ''rls_deal'')',
        'select public.list_all_banners(''rls_customer'')',
        'select public.create_banner(''rls_customer'', ''Forged'', '''', ''https://example.test/b.jpg'', 0, true, '''')',
        'select public.set_banner_deal(''rls_customer'', ''rls_banner'', ''rls_deal'')',
        'select public.set_banner_active(''rls_customer'', ''rls_banner'', false)',
        'select public.delete_banner(''rls_customer'', ''rls_banner'')',
        'select public.update_delivery_settings(''rls_customer'', 1, 0, 27.7, 85.3, ''[[27.6,85.2],[27.8,85.4],[27.6,85.4]]''::jsonb, 1)',
        'select public.get_delivery_settings(''rls_customer'')',
        'select public.list_orders_for_admin(''rls_customer'', 0, 9999999999999)',
        'select public.list_all_orders_for_admin(''rls_customer'', '''')',
        'select public.advance_order_status(''rls_customer'', ''rls_order'', ''PACKING'')',
        'select public.set_order_invoice(''rls_customer'', ''rls_order'', ''https://example.test/i.jpg'')',
        'select public.set_order_bilty(''rls_customer'', ''rls_order'', ''https://example.test/b.jpg'')',
        'select public.set_payment_qr(''rls_customer'', ''https://example.test/qr.jpg'')',
        'select public.create_password_reset(''rls_customer'', ''9800000101'', ''123456'')',
        'select public.list_companies(''rls_customer'')',
        'select public.blacklist_company(''rls_customer'', ''ACME'', ''Forged'')',
        'select public.lift_company_blacklist(''rls_customer'', ''ACME'')',
        'select * from public.admin_analytics(''rls_customer'')',
        'select public.create_admin(''rls_customer'', ''9800000109'', ''secret'')'
    ];
    act text;
begin
    foreach act in array acts loop
        perform pg_temp.assert_denied(act, '%admin%', act);
    end loop;
end
$$;

-- A customer cannot complete an order that is not delivered, and cannot read
-- another customer's order items.
select pg_temp.assert_denied(
    'select public.complete_order(''rls_customer'', ''rls_order'')',
    '%delivered%',
    'complete order before delivery'
);
select pg_temp.assert_denied(
    'select public.list_order_items(''rls_customer'', ''rls_other_order'')',
    '%not found%',
    'list another customer order items'
);

-- 2. A signed-in (anon/authenticated) client cannot touch the tables -------

set local role anon;

select pg_temp.assert_denied('select 1 from public.users limit 1', '%permission denied%', 'anon select users');
select pg_temp.assert_denied('select 1 from public.brands limit 1', '%permission denied%', 'anon select brands');
select pg_temp.assert_denied('select 1 from public.products limit 1', '%permission denied%', 'anon select products');
select pg_temp.assert_denied('select 1 from public.orders limit 1', '%permission denied%', 'anon select orders');
select pg_temp.assert_denied('select 1 from public.deals limit 1', '%permission denied%', 'anon select deals');
select pg_temp.assert_denied('select 1 from public.delivery_settings limit 1', '%permission denied%', 'anon select delivery_settings');
select pg_temp.assert_denied('select 1 from public.conversations limit 1', '%permission denied%', 'anon select conversations');
select pg_temp.assert_denied('select 1 from public.messages limit 1', '%permission denied%', 'anon select messages');
select pg_temp.assert_denied(
    'insert into public.brands (name) values (''Hacked'')',
    '%permission denied%',
    'anon insert brands'
);
select pg_temp.assert_denied(
    'update public.products set price = 0 where id = ''rls_product''',
    '%permission denied%',
    'anon update products'
);
select pg_temp.assert_denied(
    'insert into public.inventory (product_id, stock_quantity) values (''rls_product'', 999)',
    '%permission denied%',
    'anon insert inventory'
);
-- Inventory is readable, but only the admin RPC can change it.
select count(*) from public.inventory where product_id = 'rls_product';

reset role;

-- 3. Positive control: an ACTIVE ADMIN can perform admin actions ----------

do $$
begin
    perform public.create_brand('rls_admin', 'Admin Brand', 'Nepal');
    perform public.set_stock('rls_admin', 'rls_product', 7);
    perform public.get_delivery_settings('rls_admin');
    perform public.list_all_deals('rls_admin');
    perform public.list_all_banners('rls_admin');
    perform public.list_all_orders_for_admin('rls_admin', '');
    perform public.advance_order_status('rls_admin', 'rls_order', 'PACKING');
    perform public.set_payment_qr('rls_admin', 'https://example.test/qr.jpg');
    perform * from public.admin_analytics('rls_admin');
    raise notice 'PASS: admin actions are allowed';
end
$$;

do $$
begin
    if not exists (
        select 1 from public.brands where lower(name) = lower('Admin Brand')
    ) then
        raise exception 'FAIL: admin create_brand did not insert the row';
    end if;
    if (select stock_quantity from public.inventory where product_id = 'rls_product') <> 7 then
        raise exception 'FAIL: admin set_stock did not update inventory';
    end if;
    if (select status from public.orders where id = 'rls_order') <> 'PACKING' then
        raise exception 'FAIL: admin advance_order_status did not move the order';
    end if;
end
$$;

-- 4. Every public table must keep RLS enabled ------------------------------

do $$
declare
    t record;
begin
    for t in
        select c.relname
          from pg_class c
          join pg_namespace n on n.oid = c.relnamespace
         where n.nspname = 'public'
           and c.relkind = 'r'
           and not c.relrowsecurity
    loop
        raise exception 'FAIL: table public.% has RLS disabled', t.relname;
    end loop;
    raise notice 'PASS: all public tables have RLS enabled';
end
$$;

rollback;
