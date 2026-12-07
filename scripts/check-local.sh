#!/bin/sh
# Safe check: doesn't print environment variables, credentials, or database contents.
set -eu
BASE_URL="${1:-http://localhost:8088}"
printf '\nRePark containers:\n'
docker compose ps
printf '\nFrontend design stylesheet (expect 200 and text/css):\n'
curl -sS -o /dev/null -w 'HTTP %{http_code}; content type %{content_type}; bytes %{size_download}\n' "$BASE_URL/repark.css?v=4"
printf '\nBackend health (expect HTTP 200, status UP):\n'
curl -sS -i --max-time 10 "$BASE_URL/actuator/health" | head -n 15
printf '\nCSRF endpoint (expect HTTP 200, token body — do not share raw token):\n'
curl -sS -o /dev/null -w 'HTTP %{http_code}\n' --max-time 10 "$BASE_URL/api/auth/csrf"
