-- Adds the Inquiry and Quotation steps before an order. Safe to run more than once.
-- Reuses the orders and order_items tables:
--   INQUIRY -> QUOTED -> ORDER_RECEIVED -> PACKING -> ON_DELIVERY_ROUTE -> DELIVERED -> COMPLETED

-- 1. Two new statuses at the front of the chain.
alter table public.orders drop constraint if exists orders_status_check;
alter table public.orders add constraint orders_status_check
    check (status in (
        'INQUIRY', 'QUOTED',
        'ORDER_RECEIVED', 'PAYMENT_PENDING', 'PACKING', 'ON_DELIVERY_ROUTE',
        'DELIVERED', 'COMPLETED', 'REFUNDED', 'CANCELLED'
    ));

-- 2. The cart sends an inquiry. Same checks as place_order, but stock is not
-- reserved yet; that happens when the customer sends the order.
drop function if exists public.place_inquiry(text, jsonb, text, text, numeric, text);

create or replace function public.place_inquiry(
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
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_zone text := public.valid_text(p_delivery_zone, 40, 'Delivery zone');
    v_address text := public.valid_text(p_delivery_address, 300, 'Delivery address', true);
    v_fee numeric := round(public.valid_amount(p_delivery_fee, 'Delivery fee'), 2);
    v_key text := trim(coalesce(p_idempotency_key, ''));
    v_items_total numeric := 0;
    v_summary text := '';
    v_total numeric;
    v_existing public.orders%rowtype;
    v_item record;
begin
    perform public.assert_authenticated(v_user_id);

    if v_zone not in ('', 'InsideValley', 'OutsideValley') then
        raise exception 'Choose a delivery zone.';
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
           or char_length(e ->> 'product_id') > 128
           or jsonb_typeof(e -> 'quantity') <> 'number'
           or (e ->> 'quantity') !~ '^[0-9]{1,7}$'
           or (e ->> 'quantity')::integer < 1
    ) then
        raise exception 'Invalid item in your cart.';
    end if;

    if exists (
        select 1 from jsonb_array_elements(p_items) e
        group by (e ->> 'product_id')
        having count(*) > 1
    ) then
        raise exception 'Each product may appear only once.';
    end if;

    if (
        select count(*) from public.products p
        where p.is_active
          and p.id in (select e ->> 'product_id' from jsonb_array_elements(p_items) e)
    ) <> jsonb_array_length(p_items) then
        raise exception 'One or more products are no longer available.';
    end if;

    if v_key <> '' then
        select o.* into v_existing
        from public.orders o
        where o.user_id = v_user_id
          and o.idempotency_key = v_key
        limit 1;
        if v_existing.id is not null then
            return query
            select v_existing.id, v_existing.order_number, v_existing.status, v_existing.total;
            return;
        end if;
    end if;

    v_number := 'INQ-' || to_char(timezone('Asia/Kathmandu', now()), 'YYYYMMDD') || '-' ||
                upper(substr(replace(v_id, '-', ''), 1, 6));

    insert into public.orders (
        id, order_number, user_id, status, total, summary,
        delivery_zone, delivery_address, delivery_fee,
        ordered_at, updated_at, idempotency_key
    )
    values (
        v_id, v_number, v_user_id, 'INQUIRY', 0, '',
        v_zone, v_address, v_fee, v_now, v_now, v_key
    );

    for v_item in
        select p.id, p.name, coalesce(pp.final_price, p.price) as price,
               (e ->> 'quantity')::integer as quantity
          from jsonb_array_elements(p_items) e
          join public.products p on p.id = e ->> 'product_id'
          left join lateral public.get_product_price(p.id) pp on true
         order by p.id
    loop
        insert into public.order_items (
            order_id, product_id, product_name, unit_price, quantity, line_total
        )
        values (
            v_id, v_item.id, v_item.name, v_item.price, v_item.quantity,
            round(v_item.price * v_item.quantity, 2)
        );
        v_items_total := v_items_total + round(v_item.price * v_item.quantity, 2);
        v_summary := v_summary || case when v_summary = '' then '' else ', ' end
            || v_item.quantity || ' × ' || v_item.name;
    end loop;

    v_total := round(v_items_total + v_fee, 2);

    update public.orders o
       set total = v_total,
           summary = v_summary
     where o.id = v_id;

    insert into public.notifications (user_id, title, body, kind, order_id)
    values (
        v_user_id,
        'Inquiry ' || v_number,
        'We received your inquiry. The shop will send you a quotation.',
        'ORDER',
        v_id
    );

    return query select v_id, v_number, 'INQUIRY'::text, v_total;
end;
$$;

-- 3. The admin answers an inquiry with a quotation: items may be removed, and
-- quantity and price may only go down. A quotation can be sent again until the
-- customer orders.
drop function if exists public.send_quotation(text, text, jsonb);

create or replace function public.send_quotation(
    p_admin_id text,
    p_order_id text,
    p_items jsonb
)
returns void
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_order_id text := public.valid_id(p_order_id, 'order ID');
    v_status text;
    v_total numeric := 0;
    v_summary text := '';
begin
    perform public.assert_admin(p_admin_id);

    select o.status into v_status
      from public.orders o
     where o.id = v_order_id
       for update;

    if v_status is null then
        raise exception 'Order not found.';
    end if;

    if v_status not in ('INQUIRY', 'QUOTED') then
        raise exception 'A quotation can be sent only before the customer orders.';
    end if;

    if p_items is null
       or jsonb_typeof(p_items) <> 'array'
       or jsonb_array_length(p_items) = 0 then
        raise exception 'Keep at least one item in the quotation.';
    end if;

    if exists (
        select 1 from jsonb_array_elements(p_items) e
        where jsonb_typeof(e) <> 'object'
           or jsonb_typeof(e -> 'product_id') <> 'string'
           or jsonb_typeof(e -> 'quantity') <> 'number'
           or jsonb_typeof(e -> 'unit_price') <> 'number'
           or (e ->> 'quantity')::numeric < 1
           or (e ->> 'unit_price')::numeric < 0
    ) then
        raise exception 'Invalid quotation item.';
    end if;

    if exists (
        select 1
          from jsonb_array_elements(p_items) e
          left join public.order_items oi
            on oi.order_id = v_order_id
           and oi.product_id = e ->> 'product_id'
         where oi.product_id is null
            or (e ->> 'quantity')::integer > oi.quantity
            or (e ->> 'unit_price')::numeric > oi.unit_price
    ) then
        raise exception 'Items must be from the inquiry, and quantity and price may only go down.';
    end if;

    delete from public.order_items oi
     where oi.order_id = v_order_id
       and oi.product_id not in (
           select e ->> 'product_id' from jsonb_array_elements(p_items) e
       );

    update public.order_items oi
       set quantity = (e ->> 'quantity')::integer,
           unit_price = round((e ->> 'unit_price')::numeric, 2),
           line_total = round((e ->> 'unit_price')::numeric * (e ->> 'quantity')::integer, 2)
      from jsonb_array_elements(p_items) e
     where oi.order_id = v_order_id
       and oi.product_id = e ->> 'product_id';

    select coalesce(sum(oi.line_total), 0),
           coalesce(string_agg(oi.quantity || ' × ' || oi.product_name, ', ' order by oi.product_name), '')
      into v_total, v_summary
      from public.order_items oi
     where oi.order_id = v_order_id;

    update public.orders o
       set status = 'QUOTED',
           total = round(v_total + o.delivery_fee, 2),
           summary = v_summary,
           updated_at = v_now
     where o.id = v_order_id;
end;
$$;

-- 4. The customer accepts the quotation and sends the order. The customer may
-- only remove items; prices and quantities stay as the shop quoted them.
-- Stock is reserved now, once.
drop function if exists public.confirm_quotation(text, text, jsonb);

create or replace function public.confirm_quotation(
    p_user_id text,
    p_order_id text,
    p_keep_product_ids jsonb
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
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_user_id text := public.valid_id(p_user_id, 'user ID');
    v_order_id text := public.valid_id(p_order_id, 'order ID');
    v_order public.orders%rowtype;
    v_item record;
    v_stock integer;
    v_total numeric := 0;
    v_summary text := '';
begin
    perform public.assert_authenticated(v_user_id);

    select o.* into v_order
      from public.orders o
     where o.id = v_order_id
       for update;

    if v_order.id is null or v_order.user_id <> v_user_id then
        raise exception 'Order not found.';
    end if;

    if v_order.status <> 'QUOTED' then
        raise exception 'There is no quotation to order yet.';
    end if;

    if p_keep_product_ids is null
       or jsonb_typeof(p_keep_product_ids) <> 'array'
       or jsonb_array_length(p_keep_product_ids) = 0 then
        raise exception 'Keep at least one item to send the order.';
    end if;

    if exists (
        select 1 from jsonb_array_elements_text(p_keep_product_ids) e
        where not exists (
            select 1 from public.order_items oi
            where oi.order_id = v_order_id and oi.product_id = e
        )
    ) then
        raise exception 'That item is not part of this quotation.';
    end if;

    delete from public.order_items oi
     where oi.order_id = v_order_id
       and oi.product_id not in (
           select jsonb_array_elements_text(p_keep_product_ids)
       );

    perform 1
      from public.inventory i
      join public.order_items oi on oi.product_id = i.product_id
     where oi.order_id = v_order_id
     order by i.product_id
       for update of i;

    for v_item in
        select oi.product_id, oi.product_name, oi.quantity, oi.line_total
          from public.order_items oi
         where oi.order_id = v_order_id
         order by oi.product_id
    loop
        select i.stock_quantity into v_stock
          from public.inventory i
         where i.product_id = v_item.product_id;

        if v_stock is null then
            raise exception 'Stock is not tracked for %.', v_item.product_name;
        end if;

        if v_stock < v_item.quantity then
            raise exception 'Only % left in stock for %.', v_stock, v_item.product_name;
        end if;

        update public.inventory i
           set stock_quantity = i.stock_quantity - v_item.quantity,
               updated_at = v_now
         where i.product_id = v_item.product_id;

        v_total := v_total + v_item.line_total;
        v_summary := v_summary || case when v_summary = '' then '' else ', ' end
            || v_item.quantity || ' × ' || v_item.product_name;
    end loop;

    update public.orders o
       set status = 'ORDER_RECEIVED',
           total = round(v_total + o.delivery_fee, 2),
           summary = v_summary,
           ordered_at = v_now,
           updated_at = v_now
     where o.id = v_order_id;

    return query
    select o.id, o.order_number, o.status, o.total
      from public.orders o
     where o.id = v_order_id;
end;
$$;

-- 5. Cancel now also closes an inquiry or quotation. No stock was reserved
-- there, so none goes back.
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

    if v_order.status not in ('INQUIRY', 'QUOTED', 'ORDER_RECEIVED', 'PAYMENT_PENDING', 'PACKING') then
        raise exception 'This order can no longer be cancelled because it has been dispatched.';
    end if;

    if exists (
        select 1 from public.payments p
        where p.order_id = v_order_id
          and p.status in ('PAID', 'REFUND_PENDING')
    ) then
        raise exception 'This order is already paid. Ask the shop to refund it.';
    end if;

    if v_order.status not in ('INQUIRY', 'QUOTED')
       and not exists (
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

-- 6. Notification text for the two new steps.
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
        when 'INQUIRY' then 'We received your inquiry. The shop will send you a quotation.'
        when 'QUOTED' then 'The shop sent you a quotation. Open it to check the prices.'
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

-- 7. Permissions.
grant execute on function public.place_inquiry(text, jsonb, text, text, numeric, text) to anon, authenticated;
grant execute on function public.send_quotation(text, text, jsonb) to anon, authenticated;
grant execute on function public.confirm_quotation(text, text, jsonb) to anon, authenticated;
grant execute on function public.cancel_order(text, text, text) to anon, authenticated;

-- 8. Analytics counts orders, not inquiries or quotations.
drop function if exists public.admin_analytics(text);
create or replace function public.admin_analytics(p_admin_id text)
returns table (
    total_users bigint,
    total_customers bigint,
    total_admins bigint,
    new_users_30d bigint,
    total_orders bigint,
    open_orders bigint,
    completed_orders bigint,
    refunded_orders bigint,
    orders_30d bigint,
    order_value_total numeric,
    paid_revenue numeric,
    refunded_amount numeric,
    pending_payments bigint,
    failed_payments bigint,
    low_stock_products bigint,
    out_of_stock_products bigint,
    total_products bigint,
    total_brands bigint,
    total_categories bigint,
    total_grades bigint,
    active_deals bigint,
    generated_at bigint
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
    v_now bigint := (extract(epoch from now()) * 1000)::bigint;
    v_since bigint := v_now - 30::bigint * 86400000;
begin
    perform public.assert_admin(p_admin_id);

    return query
    select
        (select count(*) from public.users),
        (select count(*) from public.users u where u.role = 'CUSTOMER'),
        (select count(*) from public.users u where u.role = 'ADMIN'),
        (select count(*) from public.users u where u.created_at >= v_since),
        (select count(*) from public.orders o
          where o.status not in ('INQUIRY', 'QUOTED')),
        (select count(*) from public.orders o
          where o.status not in ('INQUIRY', 'QUOTED', 'COMPLETED', 'REFUNDED')),
        (select count(*) from public.orders o where o.status = 'COMPLETED'),
        (select count(*) from public.orders o where o.status = 'REFUNDED'),
        (select count(*) from public.orders o
          where o.ordered_at >= v_since
            and o.status not in ('INQUIRY', 'QUOTED')),
        (select coalesce(sum(o.total), 0) from public.orders o
          where o.status not in ('INQUIRY', 'QUOTED', 'REFUNDED')),
        (select coalesce(sum(p.amount), 0) from public.payments p
          where p.status = 'PAID'),
        (select coalesce(sum(p.amount), 0) from public.payments p
          where p.status = 'REFUNDED'),
        (select count(*) from public.payments p
          where p.status in ('PENDING', 'REFUND_PENDING')),
        (select count(*) from public.payments p where p.status = 'FAILED'),
        (select count(*) from public.products pr
           left join public.inventory i on i.product_id = pr.id
          where pr.is_active
            and coalesce(i.stock_quantity, 0) between 1 and 5),
        (select count(*) from public.products pr
           left join public.inventory i on i.product_id = pr.id
          where pr.is_active and coalesce(i.stock_quantity, 0) = 0),
        (select count(*) from public.products),
        (select count(*) from public.brands),
        (select count(*) from public.categories),
        (select count(*) from public.grades),
        (select count(*) from public.active_deals),
        v_now;
end;
$$;


grant execute on function public.admin_analytics(text) to anon, authenticated;
