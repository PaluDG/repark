#!/bin/sh
# Called by official PostgreSQL Docker entrypoint on a NEW database volume only.
set -eu
psql --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" -v ON_ERROR_STOP=1 \
  -v app_password="$APP_DB_PASSWORD" -v migration_password="$MIGRATION_DB_PASSWORD" <<'SQL'
CREATE ROLE repark_app LOGIN PASSWORD :'app_password';
CREATE ROLE repark_migrator LOGIN PASSWORD :'migration_password';
GRANT CONNECT ON DATABASE repark TO repark_app, repark_migrator;
GRANT CREATE ON DATABASE repark TO repark_migrator;
GRANT USAGE ON SCHEMA public TO repark_app;
GRANT USAGE, CREATE ON SCHEMA public TO repark_migrator;
ALTER DEFAULT PRIVILEGES FOR ROLE repark_migrator IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO repark_app;
SQL
