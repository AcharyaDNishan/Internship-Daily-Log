#!/usr/bin/env bash
# Runs the SQL test suite against a temporary local PostgreSQL database.
# Requires a running PostgreSQL server and permission to create a database.
# It never touches the hosted Supabase project.

set -euo pipefail

cd "$(dirname "$0")/../.."

DB="spc_sql_tests_$$"
export PGHOST="${PGHOST:-}"
export PGPORT="${PGPORT:-5432}"

cleanup() {
    dropdb --if-exists "$DB" >/dev/null 2>&1 || true
}
trap cleanup EXIT

createdb "$DB"
echo "== Applying test bootstrap and schema =="
psql -v ON_ERROR_STOP=1 -q -d "$DB" -f supabase/tests/setup.sql
psql -v ON_ERROR_STOP=1 -q -d "$DB" -f supabase/schema.sql >/dev/null

for test in \
    supabase/tests/rls_admin_test.sql \
    supabase/tests/delivery_quote_test.sql \
    supabase/tests/deal_pricing_test.sql \
    supabase/tests/rate_limit_test.sql \
    supabase/tests/validation_test.sql \
    supabase/tests/auth_test.sql \
    supabase/tests/unicode_test.sql \
    supabase/tests/order_idempotency_test.sql \
    supabase/tests/payment_test.sql \
    supabase/tests/account_deletion_test.sql \
    supabase/tests/storage_security_test.sql \
    supabase/tests/chat_privacy_test.sql \
    supabase/tests/smoke_e2e.sql
do
    echo "== $test =="
    psql -v ON_ERROR_STOP=1 -q -d "$DB" -f "$test"
done

echo "ALL SQL TESTS PASSED"
