#!/bin/sh
# Synchronize DB roles with local .env without dropping data/volumes.
# Uses Postgres LOCAL Unix-socket authentication as the DB superuser.
# Compose must already have started the db container.
set -eu
cd "$(dirname "$0")/.."

docker compose exec -T db sh -eu -c '
  : "${POSTGRES_PASSWORD:?POSTGRES_PASSWORD missing in db container}"
  : "${APP_DB_PASSWORD:?APP_DB_PASSWORD missing in db container}"
  : "${MIGRATION_DB_PASSWORD:?MIGRATION_DB_PASSWORD missing in db container}"
  exec psql -U postgres -d repark -X -q -v ON_ERROR_STOP=1 \
    -v "pg_password=$POSTGRES_PASSWORD" \
    -v "app_password=$APP_DB_PASSWORD" \
    -v "migration_password=$MIGRATION_DB_PASSWORD"
' <<'SQL'
SELECT 'CREATE ROLE repark_app LOGIN'
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'repark_app')
\gexec
SELECT 'CREATE ROLE repark_migrator LOGIN'
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'repark_migrator')
\gexec
ALTER ROLE postgres WITH LOGIN PASSWORD :'pg_password';
ALTER ROLE repark_app WITH LOGIN PASSWORD :'app_password';
ALTER ROLE repark_migrator WITH LOGIN PASSWORD :'migration_password';
GRANT CONNECT ON DATABASE repark TO repark_app, repark_migrator;
GRANT CREATE ON DATABASE repark TO repark_migrator;
GRANT USAGE ON SCHEMA public TO repark_app;
GRANT USAGE, CREATE ON SCHEMA public TO repark_migrator;
ALTER DEFAULT PRIVILEGES FOR ROLE repark_migrator IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO repark_app;
ALTER DEFAULT PRIVILEGES FOR ROLE repark_migrator IN SCHEMA public
  GRANT USAGE, SELECT ON SEQUENCES TO repark_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO repark_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO repark_app;
SQL
printf '\nRePark database roles synchronized with the db container environment.\n'
