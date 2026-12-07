# Troubleshooting RePark

Most setup issues are easier to solve by checking which service is failing first. The web page can load even when the API isn't ready, so an accessible login screen doesn't necessarily mean everything has started.

## First, check the services

```bash
docker compose ps -a
sh scripts/check-local.sh
```

RePark has three services: `db` (PostgreSQL), `api` (Spring Boot), and `web` (Nginx + Angular). Start with their individual logs:

```bash
docker compose logs --tail=100 db
docker compose logs --tail=150 api
docker compose logs --tail=80 web
```

## The page loads, but the API returns 502

Nginx is serving the frontend but can't get a response from Spring Boot. Check the `api` logs for the last startup exception. The important line is often near `Caused by:`. After a container restart, the API can also take a little time to become ready.

```bash
curl -i http://localhost:8088/actuator/health
docker compose exec -T web sh -c 'wget -S -O - http://api:8080/actuator/health'
```

If the first command fails but the second works, inspect the Nginx configuration and logs. Otherwise, fix the API startup issue first.

## PostgreSQL rejects a password or reports a missing role

RePark creates database roles on the first initialization of a fresh volume. Changing `.env` later doesn't update passwords already stored in PostgreSQL. With a trusted local `.env`, you can reconcile the role passwords without deleting data:

```bash
docker compose up -d db
sh scripts/sync-db-roles.sh
docker compose restart api
```

This uses the current credentials from the database container; it doesn't drop your tables or accounts.

## A login works, but parking requests fail

The session smoke test checks authentication, session persistence, resident endpoints, and a safe invalid write request:

```bash
python3 scripts/check-session.py
```

It asks for a test account password privately. Don't share passwords, session cookies, or raw CSRF tokens in bug reports. If `/api/spots` fails with 500, inspect the API stack trace: an internal server exception isn't the same as an account permission problem.

If you want to check database read permissions without changing data:

```bash
sh scripts/check-spot-db.sh
```

## The interface looks unstyled

RePark serves its main stylesheet at `/repark.css?v=4`. In your browser's Network tab, check that it returns HTTP 200 with `Content-Type: text/css`. Try a hard refresh, then check whether the correct web image was rebuilt:

```bash
docker compose up -d --build --no-deps web
```

## Live parking changes aren't appearing

Open the browser's Network tab and look for `/api/events`. A long-running request is normal for Server-Sent Events. It should have status 200 and a `text/event-stream` response. If the stream disconnects, the browser reconnects and falls back to short polling until it succeeds.

## Please don't delete the database to fix a startup issue

Avoid `docker compose down -v`: the `-v` flag removes your PostgreSQL data volume. Also don't randomly regenerate `EMAIL_ENCRYPTION_KEY` or `EMAIL_LOOKUP_KEY` after creating accounts. If either key changes without a migration, stored account emails can become inaccessible.

To stop services without deleting the database:

```bash
docker compose down
```
