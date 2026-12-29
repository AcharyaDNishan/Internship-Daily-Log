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
    if not exists (select 1 from pg_roles where rolname = 'service_role') then
        create role service_role nologin;
    end if;
end
$$;

create schema if not exists storage;

create table if not exists storage.buckets (
    id text primary key,
    name text not null,
    public boolean not null default true,
    file_size_limit bigint,
    allowed_mime_types text[]
);

create table if not exists storage.objects (
    id text primary key default gen_random_uuid()::text,
    bucket_id text,
    name text
);

alter table storage.objects enable row level security;

-- Supabase grants clients access to the storage schema and lets the policies
-- on storage.objects decide each read and write.
grant usage on schema storage to anon, authenticated;
grant all on table storage.objects to anon, authenticated;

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
