#!/bin/sh
# Read-only diagnostics for Docker startup failures. No volume/credential changes.
set -u
printf '\n== Compose configuration ==\n'
if ! docker compose config --quiet; then
  printf 'Compose configuration invalid. Check .env names, but do not share secret values.\n'
  exit 1
fi
printf '\n== All containers, including exited ==\n'
docker compose ps -a
for svc in api web; do
  printf '\n== %s state ==\n' "$svc"
  cid=$(docker compose ps -a -q "$svc" 2>/dev/null || true)
  if [ -z "$cid" ]; then
    printf '%s container not created\n' "$svc"
  else
    docker inspect --format 'status={{.State.Status}} exit_code={{.State.ExitCode}} oom_killed={{.State.OOMKilled}} restart_count={{.RestartCount}} error={{.State.Error}}' "$cid" || true
  fi
done
printf '\n== API log (last 180 lines) ==\n'
docker compose logs --no-color --tail=180 api || true
printf '\n== Web log (last 100 lines) ==\n'
docker compose logs --no-color --tail=100 web || true
printf '\nDo not post .env or secrets; redact any credentials/tokens from logs before sharing.\n'
