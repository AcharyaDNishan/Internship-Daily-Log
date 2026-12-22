-- Rate-limit assertions.
--
-- Sensitive public RPCs and the send-push Edge Function count calls in a fixed
-- window. These assertions prove that clients cannot reach the limiter helpers
-- directly, that the window blocks after the limit, and that a public RPC
-- returns a clear error once its limit is used up. The script rolls back all
-- rows.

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

-- 1. Internal limiter helpers and table are not callable by clients ---------

set local role anon;

select pg_temp.assert_denied(
    'select public.rate_limit_hit(''test'', ''1'', 10, 60)',
    '%permission denied%',
    'anon call rate_limit_hit'
);
select pg_temp.assert_denied(
    'select public.enforce_rate_limit(''test'', ''1'', 10, 60)',
    '%permission denied%',
    'anon call enforce_rate_limit'
);
select pg_temp.assert_denied(
    'select * from public.request_rate_limits',
    '%permission denied%',
    'anon read request_rate_limits'
);

reset role;

-- 2. Fixed window: allows up to the limit, blocks after, resets on expiry ---

do $$
declare
    i integer;
begin
    delete from public.request_rate_limits where scope = 'test_window';

    for i in 1..3 loop
        if not public.rate_limit_hit('test_window', 'client-a', 3, 60) then
            raise exception 'FAIL: hit % was blocked before the limit', i;
        end if;
    end loop;

    if public.rate_limit_hit('test_window', 'client-a', 3, 60) then
        raise exception 'FAIL: hit over the limit was allowed';
    end if;
    raise notice 'PASS: fixed window blocks after the limit';

    if not public.rate_limit_hit('test_window', 'client-b', 3, 60) then
        raise exception 'FAIL: another identity was blocked by the first';
    end if;
    raise notice 'PASS: each identity has its own bucket';

    update public.request_rate_limits
       set expires_at = (extract(epoch from now()) * 1000)::bigint - 1
     where scope = 'test_window' and identity = 'client-a';

    if not public.rate_limit_hit('test_window', 'client-a', 3, 60) then
        raise exception 'FAIL: expired window was not reset';
    end if;
    raise notice 'PASS: expired window starts a new count';
end
$$;

-- 3. A public RPC is blocked with a clear message after its limit ----------

do $$
declare
    i integer;
    v_blocked boolean := false;
begin
    -- verify_login allows 10 calls per phone in 5 minutes, but the account
    -- failure lock stops it after 5 wrong passwords.
    for i in 1..11 loop
        begin
            perform public.verify_login('9800000999', 'wrong');
        exception when others then
            if sqlerrm ilike '%too many%' then
                v_blocked := true;
                raise notice 'PASS: verify_login blocked on call % (%)', i, sqlerrm;
                exit;
            end if;
            raise;
        end;
    end loop;

    if not v_blocked then
        raise exception 'FAIL: verify_login was not rate limited';
    end if;
end
$$;

-- 4. Failed passwords lock the account from every IP ----------------------

do $$
declare
    i integer;
    v_blocked boolean := false;
    v_session record;
begin
    insert into public.users (id, phone_number, role, password_hash)
    values (
        'rl_lock_user', '9800000998', 'CUSTOMER',
        extensions.crypt('correct-password', extensions.gen_salt('bf'))
    )
    on conflict (id) do update set password_hash = excluded.password_hash;

    -- Each wrong password comes from a new IP address, so per-IP limits cannot
    -- explain the block. The account lock must stop the sixth attempt.
    for i in 1..6 loop
        perform set_config(
            'request.headers',
            jsonb_build_object('x-forwarded-for', '10.0.0.' || i)::text,
            true
        );
        begin
            perform public.issue_session('9800000998', 'wrong-password');
        exception when others then
            if sqlerrm ilike '%incorrect phone number or password%' then
                continue;
            end if;
            if sqlerrm ilike '%too many failed%' then
                v_blocked := true;
                raise notice 'PASS: account locked on call % from a new IP (%)', i, sqlerrm;
                exit;
            end if;
            raise;
        end;
    end loop;

    if not v_blocked then
        raise exception 'FAIL: issue_session was not locked after repeated failures';
    end if;

    -- verify_login shares the same lock, so switching RPCs does not help.
    begin
        perform public.verify_login('9800000998', 'correct-password');
        raise exception 'FAIL: verify_login was allowed on a locked account';
    exception when others then
        if sqlerrm not ilike '%too many failed%' then
            raise;
        end if;
        raise notice 'PASS: verify_login is blocked by the account lock';
    end;

    -- A successful sign-in clears the account failure count.
    delete from public.request_rate_limits
    where scope in (
        'login:fail:account', 'login:fail:ip', 'login:account',
        'issue_session:ip', 'issue_session:phone',
        'verify_login:ip', 'verify_login:phone'
    );

    for i in 1..4 loop
        perform set_config(
            'request.headers',
            jsonb_build_object('x-forwarded-for', '10.1.0.' || i)::text,
            true
        );
        begin
            perform public.issue_session('9800000998', 'wrong-password');
        exception when others then
            null;
        end;
    end loop;

    perform set_config('request.headers', '{}', true);
    select * into v_session
    from public.issue_session('9800000998', 'correct-password');
    if v_session.user_id <> 'rl_lock_user' then
        raise exception 'FAIL: correct password did not sign in after 4 failures';
    end if;

    for i in 1..4 loop
        perform set_config(
            'request.headers',
            jsonb_build_object('x-forwarded-for', '10.2.0.' || i)::text,
            true
        );
        begin
            perform public.issue_session('9800000998', 'wrong-password');
        exception when others then
            null;
        end;
    end loop;

    perform set_config('request.headers', '{}', true);
    select * into v_session
    from public.issue_session('9800000998', 'correct-password');
    if v_session.user_id <> 'rl_lock_user' then
        raise exception 'FAIL: successful sign-in did not clear the failure count';
    end if;
    raise notice 'PASS: successful sign-in clears the account failure count';
end
$$;

rollback;
