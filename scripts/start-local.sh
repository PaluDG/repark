#!/bin/sh
# Start RePark safely on an EXISTING OR FRESH PostgreSQL named volume.
# Requires Docker Compose. Does not erase any database volume.
set -eu
cd "$(dirname "$0")/.."
if [ ! -f .env ]; then
  echo 'Missing .env - add one before continuing.' >&2
  exit 1
fi
printf '%s\n' 'Checking Docker Compose configuration...'
docker compose config --quiet
printf '%s\n' 'Starting PostgreSQL...'
docker compose up -d --wait db
printf '%s\n' 'Reconciling database roles/passwords with .env (without resetting the database)...'
sh scripts/sync-db-roles.sh
printf '%s\n' 'Building and starting Spring Boot API and Angular web container...'
docker compose up -d --build api web
printf '\nCurrent container states:\n'
docker compose ps -a
printf '\nFor API status: sh scripts/check-local.sh\n'
printf 'If the API exits, read: docker compose logs --no-color --tail=150 api\n'
