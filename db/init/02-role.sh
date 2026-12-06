#!/bin/sh
(
    set -eu
    psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
        --set=ON_ERROR_STOP=1 --set=app_password="$SIM_DB_PASSWORD" <<'SQL'
CREATE ROLE simulator_app LOGIN PASSWORD :'app_password';
REVOKE CONNECT ON DATABASE simulator FROM PUBLIC;
GRANT CONNECT ON DATABASE simulator TO simulator_app;
GRANT USAGE ON SCHEMA public TO simulator_app;
GRANT SELECT, INSERT, UPDATE ON public.best_times TO simulator_app;
SQL
)
