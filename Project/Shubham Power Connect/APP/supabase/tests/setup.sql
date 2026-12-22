-- Minimal Supabase stand-ins for running the schema and SQL tests on a plain
-- local PostgreSQL database. On hosted Supabase these objects already exist.

do $$
begin
    if not exists (select 1 from pg_roles where rolname = 'anon') then
        create role anon nologin;
    end if;
    if not exists (select 1 from pg_roles where rolname = 'authenticated') then
        create role authenticated nologin;
    end if;
end
$$;

create schema if not exists storage;

create table if not exists storage.buckets (
    id text primary key,
    name text not null,
    public boolean not null default true
);

create table if not exists storage.objects (
    id text primary key default gen_random_uuid()::text,
    bucket_id text,
    name text
);

alter table storage.objects enable row level security;

-- Supabase Realtime broadcast entry point used by the schema triggers.
create schema if not exists realtime;
create or replace function realtime.send(
    payload jsonb,
    event text,
    topic text,
    private boolean default false
)
returns void
language sql
as $$
    select;
$$;
