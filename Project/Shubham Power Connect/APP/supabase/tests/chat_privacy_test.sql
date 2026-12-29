-- Chat privacy assertions.
--
-- A conversation has exactly two people: one customer and one admin. Only
-- those two may list the chat, read the lines, post a line, mark it read or
-- count it as unread. Another admin gets nothing. The script runs in a
-- transaction that is rolled back, so it leaves no rows behind.

begin;

insert into public.users (id, phone_number, role, password_hash)
values
    ('chatp_customer', '9800000201', 'CUSTOMER', 'x'),
    ('chatp_admin', '9800000202', 'ADMIN', 'x'),
    ('chatp_other_admin', '9800000203', 'ADMIN', 'x'),
    ('chatp_other_customer', '9800000204', 'CUSTOMER', 'x')
on conflict (id) do nothing;

create or replace function pg_temp.assert_denied(sql text, label text)
returns void
language plpgsql
as $$
begin
    begin
        execute sql;
    exception when others then
        if sqlerrm ilike '%does not belong to you%' then
            raise notice 'PASS: %', label;
            return;
        end if;
        raise exception 'FAIL: % raised an unexpected error: %', label, sqlerrm;
    end;
    raise exception 'FAIL: % was allowed', label;
end;
$$;

-- The customer opens the chat and writes one line.
select public.start_conversation('chatp_customer', 'chatp_admin');

do $$
declare
    v_conv uuid;
    v_rows integer;
begin
    select c.id into v_conv
      from public.conversations c
     where c.customer_id = 'chatp_customer' and c.admin_id = 'chatp_admin';

    if v_conv is null then
        raise exception 'FAIL: the chat was not created';
    end if;

    perform public.send_chat_message('chatp_customer', v_conv, 'Private line');

    -- Both people in the chat see it.
    select count(*) into v_rows from public.chat_messages('chatp_customer', v_conv);
    if v_rows <> 1 then
        raise exception 'FAIL: the customer cannot read the chat (%)', v_rows;
    end if;
    select count(*) into v_rows from public.chat_messages('chatp_admin', v_conv);
    if v_rows <> 1 then
        raise exception 'FAIL: the admin cannot read the chat (%)', v_rows;
    end if;

    -- Nobody else sees it.
    select count(*) into v_rows from public.chat_conversations('chatp_other_admin');
    if v_rows <> 0 then
        raise exception 'FAIL: another admin listed the chat';
    end if;
    select count(*) into v_rows from public.chat_conversations('chatp_other_customer');
    if v_rows <> 0 then
        raise exception 'FAIL: another customer listed the chat';
    end if;

    if public.unread_count('chatp_other_admin') <> 0 then
        raise exception 'FAIL: another admin has an unread count for the chat';
    end if;
    if public.unread_count('chatp_admin') <> 1 then
        raise exception 'FAIL: the admin unread count is wrong';
    end if;

    -- Only the admin of the chat gets a notice of the new line.
    select count(*) into v_rows
      from public.notifications n
     where n.kind = 'CHAT' and n.conversation_id = v_conv::text
       and n.user_id = 'chatp_other_admin';
    if v_rows <> 0 then
        raise exception 'FAIL: another admin got a copy of the message';
    end if;
    select count(*) into v_rows
      from public.notifications n
     where n.kind = 'CHAT' and n.conversation_id = v_conv::text
       and n.user_id = 'chatp_admin';
    if v_rows <> 1 then
        raise exception 'FAIL: the admin of the chat got % notices', v_rows;
    end if;

    perform pg_temp.assert_denied(
        format('select * from public.chat_messages(%L, %L)', 'chatp_other_admin', v_conv),
        'another admin cannot read the chat'
    );
    perform pg_temp.assert_denied(
        format('select public.send_chat_message(%L, %L, %L)', 'chatp_other_admin', v_conv, 'Forged'),
        'another admin cannot post to the chat'
    );
    perform pg_temp.assert_denied(
        format('select public.mark_messages_read(%L, %L)', 'chatp_other_admin', v_conv),
        'another admin cannot mark the chat read'
    );
    perform pg_temp.assert_denied(
        format('select * from public.chat_messages(%L, %L)', 'chatp_other_customer', v_conv),
        'another customer cannot read the chat'
    );
end;
$$;

rollback;
