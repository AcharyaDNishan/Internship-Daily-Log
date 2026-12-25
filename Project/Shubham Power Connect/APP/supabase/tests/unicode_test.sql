-- Unicode storage assertions.
--
-- Emoji and accented characters must pass validation and come back unchanged
-- from profiles, catalog rows, products and chat messages. Length limits count
-- characters (not bytes), so a name full of emoji is allowed up to the limit.
-- The script runs in a transaction that is rolled back.

begin;

insert into public.users (id, phone_number, role, password_hash)
values
    ('uni_customer', '9800000941', 'CUSTOMER', 'x'),
    ('uni_admin', '9800000942', 'ADMIN', 'x')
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

-- 1. Profiles keep emoji and accented text ----------------------------------

do $$
declare
    v_name text := repeat('😀', 120);
    v_saved_name text;
    v_saved_company text;
    v_saved_location text;
begin
    perform public.save_profile(
        'uni_customer',
        v_name,
        'कंपनी 🚀 Pvt. Ltd.',
        '',
        'Kathmandu 😀',
        ''
    );
    select representative_name, company_name, location_address
      into v_saved_name, v_saved_company, v_saved_location
      from public.users
     where id = 'uni_customer';

    if v_saved_name <> v_name then
        raise exception 'FAIL: emoji name was changed on save';
    end if;
    if v_saved_company <> 'कंपनी 🚀 Pvt. Ltd.' then
        raise exception 'FAIL: company name was changed on save: %', v_saved_company;
    end if;
    if v_saved_location <> 'Kathmandu 😀' then
        raise exception 'FAIL: location was changed on save: %', v_saved_location;
    end if;
    raise notice 'PASS: profile stores emoji and accented characters';
end
$$;

select pg_temp.assert_denied(
    'select public.save_profile(''uni_customer'', repeat(''😀'', 121), '''', '''', '''', '''')',
    '%too long%',
    'name length counts Unicode characters, not bytes'
);

-- 2. Catalog and products keep emoji and accented text ----------------------

do $$
declare
    v_brand text;
    v_category text;
    v_grade text;
    v_product text;
    v_description text;
    v_conversation uuid;
    v_body text;
begin
    perform public.create_brand('uni_admin', 'Bränder 😀', 'Népal');
    select id into v_brand from public.list_brands() where name = 'Bränder 😀';
    if v_brand is null then
        raise exception 'FAIL: unicode brand was not saved';
    end if;

    perform public.create_category('uni_admin', 'Catégorie 🚀', false, null);
    select id into v_category from public.list_categories() where name = 'Catégorie 🚀';
    if v_category is null then
        raise exception 'FAIL: unicode category was not saved';
    end if;

    perform public.create_grade('uni_admin', 'Grāde ✨', false, null);
    select id into v_grade from public.list_grades() where name = 'Grāde ✨';
    if v_grade is null then
        raise exception 'FAIL: unicode grade was not saved';
    end if;

    perform public.create_product(
        'uni_admin',
        'Produit Élégant ✨',
        'Description avec émoji 🚀 et accents',
        v_brand, v_category, v_grade, 100, '', 5
    );
    select id, description into v_product, v_description
      from public.list_products()
     where name = 'Produit Élégant ✨';
    if v_product is null then
        raise exception 'FAIL: unicode product was not saved';
    end if;
    if v_description <> 'Description avec émoji 🚀 et accents' then
        raise exception 'FAIL: product description was changed: %', v_description;
    end if;
    raise notice 'PASS: catalog and product store emoji and accented characters';

    select conversation_id into v_conversation
      from public.start_conversation('uni_customer', 'uni_admin');
    perform public.send_message('uni_customer', v_conversation, 'Bonjour 👋 Ça va ? 😀');
    select body into v_body
      from public.list_messages('uni_customer', v_conversation)
     limit 1;
    if v_body <> 'Bonjour 👋 Ça va ? 😀' then
        raise exception 'FAIL: chat message was changed: %', v_body;
    end if;
    raise notice 'PASS: chat stores emoji and accented characters';
end
$$;

-- Chat length is also counted in characters.
select pg_temp.assert_denied(
    'select public.send_chat_message(''uni_customer'', (select id from public.conversations where customer_id = ''uni_customer'' limit 1), repeat(''😀'', 2001))',
    '%too long%',
    'chat message length counts Unicode characters, not bytes'
);

rollback;
