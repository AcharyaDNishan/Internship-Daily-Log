-- Delivery quoting assertions for the SQL fee engine.
-- Runs in a transaction that is rolled back.

begin;

create or replace function pg_temp.assertEquals(actual double precision, expected double precision, label text)
returns void language plpgsql as $$
begin
    if actual is distinct from expected then
        raise exception 'FAIL: %: expected %, got %', label, expected, actual;
    end if;
    raise notice 'PASS: %', label;
end
$$;

create or replace function pg_temp.assertEquals(actual boolean, expected boolean, label text)
returns void language plpgsql as $$
begin
    if actual is distinct from expected then
        raise exception 'FAIL: %: expected %, got %', label, expected, actual;
    end if;
    raise notice 'PASS: %', label;
end
$$;

insert into public.users (id, phone_number, role, password_hash)
values ('quote_admin', '9800000201', 'ADMIN', 'x')
on conflict (id) do nothing;

-- 1. Haversine distance ----------------------------------------------------
select pg_temp.assertEquals(
    0.0::double precision,
    round(public.haversine_km(27.7, 85.3, 27.7, 85.3)::numeric, 5)::double precision,
    'same point has zero distance'
);

-- One degree of latitude is about 111.2 km.
select pg_temp.assertEquals(
    true,
    abs(public.haversine_km(27.0, 85.0, 28.0, 85.0) - 111.195) < 0.5,
    'one degree of latitude is about 111 km'
);

-- Same latitude, different longitude is shorter than a degree of latitude.
select pg_temp.assertEquals(
    true,
    public.haversine_km(27.0, 85.0, 27.0, 86.0) < public.haversine_km(27.0, 85.0, 28.0, 85.0),
    'longitude distance shrinks by cos(latitude)'
);

-- 2. Valley detection ------------------------------------------------------
select pg_temp.assertEquals(
    true,
    public.is_inside_kathmandu_valley(27.7172, 85.3240),
    'Kathmandu centre is inside the valley'
);
select pg_temp.assertEquals(
    false,
    public.is_inside_kathmandu_valley(28.2096, 83.9856),
    'Pokhara is outside the valley'
);
select pg_temp.assertEquals(
    false,
    public.is_inside_kathmandu_valley(0, 0),
    'zero coordinates are outside the valley'
);

-- 3. Quote uses rate, minimum fee and distance -----------------------------

-- Configure a known rate and minimum fee as an admin.
select public.update_delivery_settings(
    'quote_admin',
    50.00,
    25.00,
    27.69017327651295,
    85.27912908697715,
    '[[27.813,85.245],[27.827,85.330],[27.790,85.380],[27.775,85.430],[27.755,85.470],[27.730,85.530],[27.680,85.560],[27.640,85.560],[27.600,85.540],[27.570,85.480],[27.565,85.400],[27.575,85.330],[27.600,85.270],[27.630,85.225],[27.690,85.195],[27.740,85.195],[27.780,85.215]]'::jsonb,
    1
);

-- Inside valley: fee = max(minimum, distance * rate), rounded to 2 decimals.
do $$
declare
    q record;
    expected numeric;
    distance_km double precision;
begin
    select * into q from public.quote_delivery(27.7172, 85.3240, null);
    distance_km := public.haversine_km(27.69017327651295, 85.27912908697715, 27.7172, 85.3240);
    expected := round(greatest(25.00, (distance_km * 50.00)::numeric), 2);

    if q.inside_valley is not true then
        raise exception 'FAIL: Kathmandu point should quote inside valley';
    end if;
    if q.pay_to_transport_company is not false then
        raise exception 'FAIL: inside-valley quote should not pay the transport company';
    end if;
    if q.delivery_rate_per_km <> 50.00 then
        raise exception 'FAIL: expected rate 50, got %', q.delivery_rate_per_km;
    end if;
    if q.delivery_fee <> expected then
        raise exception 'FAIL: expected fee %, got %', expected, q.delivery_fee;
    end if;
    if abs(q.distance_km - round(distance_km::numeric, 2)) > 0.001 then
        raise exception 'FAIL: expected distance %, got %', round(distance_km::numeric, 2), q.distance_km;
    end if;
    raise notice 'PASS: inside-valley quote fee=% distance=%', q.delivery_fee, q.distance_km;
end
$$;

-- A very close point hits the minimum fee.
do $$
declare
    q record;
begin
    select * into q from public.quote_delivery(27.69017327651295, 85.27912908697715, null);
    if q.delivery_fee <> 25.00 then
        raise exception 'FAIL: minimum fee should apply at zero distance, got %', q.delivery_fee;
    end if;
    raise notice 'PASS: minimum delivery fee applies';
end
$$;

-- Outside valley: fee is zero and the customer pays the transport company.
do $$
declare
    q record;
begin
    select * into q from public.quote_delivery(28.2096, 83.9856, null);
    if q.inside_valley is not false or q.delivery_fee <> 0 or q.pay_to_transport_company is not true then
        raise exception 'FAIL: outside-valley quote is wrong: %', row_to_json(q);
    end if;
    raise notice 'PASS: outside-valley quote charges no shop fee';
end
$$;

-- Explicit switch overrides the polygon detection.
do $$
declare
    q record;
begin
    select * into q from public.quote_delivery(27.7172, 85.3240, true);
    if q.inside_valley is not false or q.delivery_fee <> 0 then
        raise exception 'FAIL: outsideValley=true should produce a zero-fee quote';
    end if;
    select * into q from public.quote_delivery(28.2096, 83.9856, false);
    if q.inside_valley is not true or q.delivery_fee <= 0 then
        raise exception 'FAIL: outsideValley=false should charge the distance fee';
    end if;
    raise notice 'PASS: explicit valley switch works';
end
$$;

-- Invalid coordinates are rejected.
do $$
begin
    begin
        perform public.quote_delivery(0, 0, null);
        raise exception 'FAIL: zero coordinates were quoted';
    exception when others then
        if sqlerrm not ilike '%valid delivery location%' then
            raise;
        end if;
    end;
    begin
        perform public.quote_delivery(95, 85, null);
        raise exception 'FAIL: out-of-range latitude was quoted';
    exception when others then
        if sqlerrm not ilike '%valid delivery location%' then
            raise;
        end if;
    end;
    raise notice 'PASS: invalid coordinates are rejected';
end
$$;

-- 4. quote_delivery_for_user reads the saved profile address ---------------

insert into public.users (id, phone_number, role, password_hash, location_latitude, location_longitude)
values ('quote_user', '9800000202', 'CUSTOMER', 'x', 27.7172, 85.3240)
on conflict (id) do nothing;

do $$
declare
    q record;
begin
    select * into q from public.quote_delivery_for_user('quote_user', null);
    if q.inside_valley is not true or q.delivery_fee <= 0 then
        raise exception 'FAIL: profile quote should use the saved location: %', row_to_json(q);
    end if;
    raise notice 'PASS: profile delivery quote works';
end
$$;

rollback;
