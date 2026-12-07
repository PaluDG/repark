#!/bin/sh
# Read-only diagnostic: verifies that the RePark application database account
# can query all three tables used by GET /api/spots.
# Never prints passwords, touches application data, or changes DB privileges.
set -eu
cd "$(dirname "$0")/.."
printf 'Checking parking-list tables as the limited repark_app DB user...\n'
docker compose exec -T db sh -eu -c '
  : "${APP_DB_PASSWORD:?Database app password is not set}"
  export PGPASSWORD="$APP_DB_PASSWORD"
  exec psql -X -h 127.0.0.1 -U repark_app -d repark -v ON_ERROR_STOP=1 \
      -c "SELECT count(*) AS active_spots FROM parking_spots WHERE active = true" \
      -c "SELECT count(*) AS windows FROM availability_windows WHERE active = true" \
      -c "SELECT count(*) AS bookings FROM reservations WHERE status = '\''ACTIVE'\''"
'
printf '\nIf all three queries succeeded, please look at api logs immediately\nafter a failed GET /api/spots: docker compose logs --no-color --tail=150 api\n'
