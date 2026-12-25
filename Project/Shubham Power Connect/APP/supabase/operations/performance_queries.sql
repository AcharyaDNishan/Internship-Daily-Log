-- Read-only database performance checks for Shubham Power Connect.
--
-- Run these in Supabase Dashboard -> SQL Editor, or with psql, when the app
-- feels slow. None of them change data. Supabase Dashboard -> Reports ->
-- Database also shows live CPU, memory, connections, disk and slow queries.
--
-- For query-level totals, enable the pg_stat_statements extension once in
-- Dashboard -> Database -> Extensions, then run the first query below.

-- 1. Slowest queries by total time (needs pg_stat_statements) ---------------
select
    round(total_exec_time::numeric, 1) as total_ms,
    calls,
    round(mean_exec_time::numeric, 1) as mean_ms,
    rows,
    left(query, 220) as query
from pg_stat_statements
where dbid = (select oid from pg_database where datname = current_database())
order by total_exec_time desc
limit 20;

-- 2. Tables with the most sequential scans (possible missing index) ---------
select
    relname as table_name,
    seq_scan,
    seq_tup_read,
    idx_scan,
    n_live_tup as live_rows,
    n_dead_tup as dead_rows
from pg_stat_user_tables
order by seq_tup_read desc
limit 20;

-- 3. Indexes that are never used since the last stats reset -----------------
select
    relname as table_name,
    indexrelname as index_name,
    idx_scan,
    pg_size_pretty(pg_relation_size(indexrelid)) as index_size
from pg_stat_user_indexes
where idx_scan = 0
order by pg_relation_size(indexrelid) desc
limit 20;

-- 4. Queries running longer than one minute right now ------------------------
select
    pid,
    now() - query_start as running_for,
    state,
    left(query, 200) as query
from pg_stat_activity
where datname = current_database()
  and state <> 'idle'
  and now() - query_start > interval '1 minute'
order by running_for desc;

-- 5. Largest tables and indexes ---------------------------------------------
select
    schemaname || '.' || relname as object_name,
    pg_size_pretty(pg_total_relation_size(relid)) as total_size
from pg_catalog.pg_statio_user_tables
order by pg_total_relation_size(relid) desc
limit 20;
