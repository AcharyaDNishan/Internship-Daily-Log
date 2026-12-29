-- Adds order cancel to the live database. Safe to run more than once.
-- Paste this whole file in the Supabase SQL editor and run it.

-- 1. New columns and the CANCELLED status.
alter table public.orders add column if not exists cancel_reason text not null default '';
alter table public.orders add column if not exists cancelled_at bigint;

alter table public.orders drop constraint if exists orders_status_check;
alter table public.orders add constraint orders_status_check
    check (status in (
        'ORDER_RECEIVED', 'PAYMENT_PENDING', 'PACKING', 'ON_DELIVERY_ROUTE',
        'DELIVERED', 'COMPLETED', 'REFUNDED', 'CANCELLED'
    ));

drop index if exists public.orders_open_day_idx;
create index orders_open_day_idx
    on public.orders (ordered_at, id)
    where status not in ('COMPLETED', 'REFUNDED', 'CANCELLED');

-- 2. Order list functions now return cancel_reason.
drop function if exists public.list_my_orders(text);
drop function if exists public.list_my_orders(text, integer, integer);

create or replace function public.list_my_orders(
    p_user_id text,
    p_limit integer default 20,
    p_offset integer default 0
)
returns table (
    id text,
    order_number text,
    status text,
    total numeric,
    summary text,
    delivery_zone text,
    delivery_address text,
    delivery_fee numeric,
    invoice_url text,
    bilty_url text,
    ordered_at bigint,
    completed_at bigint,
    cancel_reason text
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_limit integer := least(greatest(coalesce(p_limit, 20), 1), 100);
    v_offset integer := greatest(coalesce(p_offset, 0), 0);
begin
    perform public.assert_authenticated(p_user_id);

    return query
    select o.id, o.order_number, o.status, o.total, o.summary,
           o.delivery_zone, o.delivery_address, o.delivery_fee,
           o.invoice_url, o.bilty_url, o.ordered_at, o.completed_at,
           o.cancel_reason
    from public.orders o
    where o.user_id = p_user_id
    order by o.ordered_at desc, o.id desc
    limit v_limit offset v_offset;
end;
$$;

drop function if exists public.list_orders_for_admin(text, bigint, bigint);
drop function if exists public.list_orders_for_admin(text, bigint, bigint, integer, integer);

create or replace function public.list_orders_for_admin(
    p_admin_id text,
    p_from bigint,
    p_to bigint,
    p_limit integer default 50,
    p_offset integer default 0
)
returns table (
    id text,
    order_number text,
    status text,
    total numeric,
    summary text,
    delivery_zone text,
    delivery_address text,
    delivery_fee numeric,
    invoice_url text,
    bilty_url text,
    ordered_at bigint,
    completed_at bigint,
    cancel_reason text
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_from bigint := coalesce(p_from, 0);
    v_to bigint := coalesce(p_to, 0);
    v_limit integer := least(greatest(coalesce(p_limit, 50), 1), 100);
    v_offset integer := greatest(coalesce(p_offset, 0), 0);
begin
    perform public.assert_admin(p_admin_id);

    if v_from < 0 or v_to < 0 or v_to < v_from then
        raise exception 'Invalid order date range.';
    end if;

    return query
        select o.id, o.order_number, o.status, o.total, o.summary,
               o.delivery_zone, o.delivery_address, o.delivery_fee,
               o.invoice_url, o.bilty_url, o.ordered_at, o.completed_at,
               o.cancel_reason
        from public.orders o
        where o.ordered_at >= v_from
          and o.ordered_at < v_to
          and o.status not in ('COMPLETED', 'REFUNDED', 'CANCELLED')
        order by o.ordered_at asc, o.id asc
        limit v_limit offset v_offset;
end;
$$;

drop function if exists public.list_all_orders_for_admin(text, text);
drop function if exists public.list_all_orders_for_admin(text, text, integer, integer);

-- Every order ever placed, newest first, for the admin order history. A blank
-- p_search returns everything; otherwise order number, summary, customer name
-- and phone number are matched.
create or replace function public.list_all_orders_for_admin(
    p_admin_id text,
    p_search text default '',
    p_limit integer default 20,
    p_offset integer default 0
)
returns table (
    id text,
    order_number text,
    status text,
    total numeric,
    summary text,
    delivery_zone text,
    delivery_address text,
    delivery_fee numeric,
    invoice_url text,
    bilty_url text,
    ordered_at bigint,
    completed_at bigint,
    cancel_reason text,
    customer_name text,
    customer_phone text
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_term text := public.valid_text(p_search, 100, 'Search text');
    v_search text := '%' || lower(trim(coalesce(p_search, ''))) || '%';
    v_limit integer := least(greatest(coalesce(p_limit, 20), 1), 100);
    v_offset integer := greatest(coalesce(p_offset, 0), 0);
begin
    perform public.assert_admin(p_admin_id);

    v_search := '%' || lower(v_term) || '%';

    return query
        select o.id, o.order_number, o.status, o.total, o.summary,
               o.delivery_zone, o.delivery_address, o.delivery_fee,
               o.invoice_url, o.bilty_url, o.ordered_at, o.completed_at,
               o.cancel_reason,
               coalesce(
                   nullif(trim(coalesce(u.company_name, '')), ''),
                   nullif(trim(coalesce(u.representative_name, '')), ''),
                   u.phone_number
               ) as customer_name,
               u.phone_number as customer_phone
        from public.orders o
        join public.users u on u.id = o.user_id
        where v_term = ''
           or lower(o.order_number) like v_search
           or lower(o.summary) like v_search
           or lower(coalesce(u.company_name, '')) like v_search
           or lower(coalesce(u.representative_name, '')) like v_search
           or lower(u.phone_number) like v_search
        order by o.ordered_at desc, o.id desc
        limit v_limit offset v_offset;
end;
$$;

-- 3. place_order tells the customer right away.
-- Creates an order, its lines and its stock reservation as one transaction.
-- Inventory rows are locked with FOR UPDATE in product-id order (deterministic,
-- so concurrent checkouts cannot deadlock), stock is checked and decremented
-- before anything becomes visible, and the total is priced from the products
-- table rather than trusted from the client.
drop function if exists public.create_order(text, numeric, text, text);

drop function if exists public.place_order(text, jsonb, text, text, numeric);

drop function if exists public.place_order(text, jsonb, text, text, numeric, text);

create or replace function public.place_order(
    p_user_id text,
    p_items jsonb,
    p_delivery_zone text default '',
    p_delivery_address text default '',
    p_delivery_fee numeric default 0,
    p_idempotency_key text default ''
)
returns table (
    id text,
    order_number text,
    status text,
    total numeric
)
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_id text := gen_random_uuid()::text;
    v_number text;
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_items_total numeric := 0;
    v_delivery_fee numeric;
    v_delivery_zone text;
    v_delivery_address text;
    v_user_id text;
    v_total numeric;
    v_summary text := '';
    v_item record;
    v_existing record;
    v_stock integer;
    v_requested integer;
    v_idempotency_key text := trim(coalesce(p_idempotency_key, ''));
begin
    v_user_id := trim(coalesce(p_user_id, ''));
    perform public.enforce_rate_limit(
        'place_order',
        public.request_client_ip() || '|' || left(v_user_id, 128),
        20,
        60
    );

    v_user_id := public.valid_id(p_user_id, 'user ID');
    perform public.assert_authenticated(v_user_id);
    v_delivery_zone := public.valid_text(p_delivery_zone, 40, 'Delivery zone');
    v_delivery_address := public.valid_text(p_delivery_address, 300, 'Delivery address', true);
    v_delivery_fee := round(public.valid_amount(p_delivery_fee, 'Delivery fee'), 2);

    if v_idempotency_key <> '' and (
        char_length(v_idempotency_key) < 8
        or char_length(v_idempotency_key) > 128
        or v_idempotency_key !~ '^[A-Za-z0-9_-]+$'
    ) then
        raise exception 'Invalid order request key.';
    end if;

    if v_delivery_zone not in ('', 'InsideValley', 'OutsideValley') then
        raise exception 'Choose a delivery zone.';
    end if;

    if not exists (select 1 from public.users u where u.id = v_user_id) then
        raise exception 'Customer not found.';
    end if;

    if p_items is null
       or jsonb_typeof(p_items) <> 'array'
       or jsonb_array_length(p_items) = 0 then
        raise exception 'Your cart is empty.';
    end if;

    if jsonb_array_length(p_items) > 100 then
        raise exception 'Your cart has too many items.';
    end if;

    if exists (
        select 1 from jsonb_array_elements(p_items) e
        where jsonb_typeof(e) <> 'object'
           or jsonb_typeof(e -> 'product_id') <> 'string'
           or (e ->> 'product_id') !~ '^[A-Za-z0-9_][A-Za-z0-9_.:@+-]*$'
           or char_length(e ->> 'product_id') > 128
    ) then
        raise exception 'Invalid product in your cart.';
    end if;

    if exists (
        select 1 from jsonb_array_elements(p_items) e
        where jsonb_typeof(e -> 'quantity') <> 'number'
           or (e ->> 'quantity') !~ '^[0-9]{1,7}$'
           or (e ->> 'quantity')::integer < 1
           or (e ->> 'quantity')::integer > 1000000
    ) then
        raise exception 'Order quantities must be whole numbers from 1 to 1000000.';
    end if;

    -- Reject duplicate products and malformed quantities up front.
    if exists (
        select 1 from jsonb_array_elements(p_items) e
        group by (e ->> 'product_id')
        having count(*) > 1
    ) then
        raise exception 'Each product may appear only once in an order.';
    end if;

    v_requested := jsonb_array_length(p_items);

    if (
        select count(*) from public.products p
        where p.is_active
          and p.id in (select e ->> 'product_id' from jsonb_array_elements(p_items) e)
    ) <> v_requested then
        raise exception 'One or more products are no longer available.';
    end if;

    -- A retried request with the same key returns the order it already made,
    -- so a timeout or double tap cannot reserve stock or create a second order.
    if v_idempotency_key <> '' then
        select o.id, o.order_number, o.status, o.total into v_existing
        from public.orders o
        where o.user_id = v_user_id
          and o.idempotency_key = v_idempotency_key
        limit 1;
        if v_existing.id is not null then
            return query
            select v_existing.id, v_existing.order_number, v_existing.status, v_existing.total;
            return;
        end if;
    end if;

    -- The order number uses the shop's local (Nepal) business day so it matches
    -- the date shown in the app. Stored timestamps stay UTC epoch milliseconds.
    v_number := 'ORD-' || to_char(timezone('Asia/Kathmandu', now()), 'YYYYMMDD') || '-' ||
                upper(substr(replace(v_id, '-', ''), 1, 6));

    -- The header exists while lines are written; the total and summary are set
    -- after the reservation loop below, all inside this same transaction.
    begin
        insert into public.orders (
            id, order_number, user_id, status, total, summary,
            delivery_zone, delivery_address, delivery_fee,
            ordered_at, updated_at, idempotency_key
        )
        values (
            v_id,
            v_number,
            v_user_id,
            'ORDER_RECEIVED',
            0,
            '',
            v_delivery_zone,
            v_delivery_address,
            v_delivery_fee,
            v_now,
            v_now,
            v_idempotency_key
        );
    exception when unique_violation then
        -- Two requests with the same key raced each other. The unique index
        -- stopped the second one before it touched stock; return the winner.
        if v_idempotency_key <> '' then
            select o.id, o.order_number, o.status, o.total into v_existing
            from public.orders o
            where o.user_id = v_user_id
              and o.idempotency_key = v_idempotency_key
            limit 1;
            if v_existing.id is not null then
                return query
                select v_existing.id, v_existing.order_number, v_existing.status, v_existing.total;
                return;
            end if;
        end if;
        raise;
    end;

    -- Lock every inventory row first, in a stable order.
    perform 1
      from public.inventory i
      join public.products p on p.id = i.product_id
     where p.id in (select e ->> 'product_id' from jsonb_array_elements(p_items) e)
     order by i.product_id
       for update of i;

    -- Each line is priced on the server. A running deal gives the lowest
    -- final price for the product; get_product_price also checks the dates.
    for v_item in
        select p.id,
               p.name,
               coalesce(pp.final_price, p.price) as price,
               (e ->> 'quantity')::integer as quantity
          from jsonb_array_elements(p_items) e
          join public.products p on p.id = e ->> 'product_id'
          left join lateral public.get_product_price(p.id) pp on true
         order by p.id
    loop
        select i.stock_quantity into v_stock
          from public.inventory i
         where i.product_id = v_item.id;

        if v_stock is null then
            raise exception 'Stock is not tracked for %.', v_item.name;
        end if;

        if v_stock < v_item.quantity then
            raise exception 'Only % left in stock for %.', v_stock, v_item.name;
        end if;

        update public.inventory
           set stock_quantity = stock_quantity - v_item.quantity,
               updated_at = v_now
         where product_id = v_item.id;

        insert into public.order_items (
            order_id, product_id, product_name, unit_price, quantity, line_total
        )
        values (
            v_id,
            v_item.id,
            v_item.name,
            v_item.price,
            v_item.quantity,
            round(v_item.price * v_item.quantity, 2)
        );

        v_items_total := v_items_total + round(v_item.price * v_item.quantity, 2);
        v_summary := v_summary
            || case when v_summary = '' then '' else ', ' end
            || v_item.quantity || ' × ' || v_item.name;
    end loop;

    v_total := round(v_items_total + v_delivery_fee, 2);

    update public.orders o
       set total = v_total,
           summary = v_summary
     where o.id = v_id;

    -- Tell the customer the order is in and which status it has. The push
    -- webhook sends this to the phone, so no app process is needed.
    insert into public.notifications (user_id, title, body, kind, order_id)
    values (
        v_user_id,
        'Order ' || v_number,
        'Your order was received. Total Rs ' || v_total || '. We will message you at each step.',
        'ORDER',
        v_id
    );

    return query select v_id, v_number, 'ORDER_RECEIVED'::text, v_total;
end;
$$;

-- 4. cancel_order.
-- The customer cancels an order that has not left the shop yet and writes
-- the reason. Reserved stock goes back once. A paid order waits for the
-- shop's refund instead.
create or replace function public.cancel_order(
    p_user_id text,
    p_order_id text,
    p_reason text
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_order_id text := public.valid_id(p_order_id, 'order ID');
    v_reason text := public.valid_text(p_reason, 200, 'Reason', true);
    v_order public.orders%rowtype;
begin
    perform public.assert_authenticated(v_user_id);

    if char_length(v_reason) < 3 then
        raise exception 'Write a short reason for the cancellation.';
    end if;

    select o.* into v_order
    from public.orders o
    where o.id = v_order_id
      for update;

    if v_order.id is null or v_order.user_id <> v_user_id then
        raise exception 'Order not found.';
    end if;

    if v_order.status = 'CANCELLED' then
        raise exception 'This order is already cancelled.';
    end if;

    if v_order.status not in ('ORDER_RECEIVED', 'PAYMENT_PENDING', 'PACKING') then
        raise exception 'This order can no longer be cancelled because it has been dispatched.';
    end if;

    if exists (
        select 1 from public.payments p
        where p.order_id = v_order_id
          and p.status in ('PAID', 'REFUND_PENDING')
    ) then
        raise exception 'This order is already paid. Ask the shop to refund it.';
    end if;

    -- Return reserved stock once. A refund already did it when flagged.
    if not exists (
        select 1 from public.payments p
        where p.order_id = v_order_id
          and p.stock_restored
    ) then
        update public.inventory i
           set stock_quantity = i.stock_quantity + oi.quantity,
               updated_at = v_now
          from public.order_items oi
         where oi.order_id = v_order_id
           and oi.product_id = i.product_id;
    end if;

    -- An unpaid payment claim from the customer is closed too.
    update public.payments p
       set status = 'FAILED',
           failure_reason = 'Order cancelled by the customer.',
           stock_restored = true,
           updated_at = v_now
     where p.order_id = v_order_id
       and p.status in ('PENDING', 'FAILED');

    update public.orders o
       set status = 'CANCELLED',
           cancel_reason = v_reason,
           cancelled_at = v_now,
           updated_at = v_now
     where o.id = v_order_id;
end;
$$;

-- 5. Cancel text in the status notification.
-- One notification for the owner each time an order changes status.
create or replace function public.notify_order_status_change()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_body text;
begin
    if new.status is not distinct from old.status then
        return new;
    end if;

    v_body := case new.status
        when 'ORDER_RECEIVED' then 'Your order was received.'
        when 'PAYMENT_PENDING' then 'Payment is pending. Open the order to see the QR code.'
        when 'PACKING' then 'Your order is being packed.'
        when 'ON_DELIVERY_ROUTE' then 'Your order is on the way.'
        when 'DELIVERED' then 'Your order was delivered. Please confirm it.'
        when 'COMPLETED' then 'Your order is complete. Thank you.'
        when 'REFUNDED' then 'Your payment was refunded and the order is closed.'
        when 'CANCELLED' then 'Your order was cancelled. Reason: ' || coalesce(new.cancel_reason, '')
        else 'Your order status is now ' || new.status || '.'
    end;

    insert into public.notifications (user_id, title, body, kind, order_id)
    values (
        new.user_id,
        'Order ' || new.order_number,
        v_body,
        'ORDER',
        new.id
    );

    return new;
end;
$$;

drop trigger if exists orders_notify_status on public.orders;
create trigger orders_notify_status
    after update of status on public.orders
    for each row
    execute function public.notify_order_status_change();

-- 6. Permissions.
grant execute on function public.list_my_orders(text, integer, integer) to anon, authenticated;
grant execute on function public.list_orders_for_admin(text, bigint, bigint, integer, integer) to anon, authenticated;
grant execute on function public.list_all_orders_for_admin(text, text, integer, integer) to anon, authenticated;
grant execute on function public.list_order_items(text, text) to anon, authenticated;
grant execute on function public.place_order(text, jsonb, text, text, numeric, text) to anon, authenticated;
grant execute on function public.advance_order_status(text, text, text) to anon, authenticated;
grant execute on function public.complete_order(text, text) to anon, authenticated;
grant execute on function public.cancel_order(text, text, text) to anon, authenticated;
grant execute on function public.set_order_invoice(text, text, text) to anon, authenticated;
