#!/usr/bin/env python3
"""RePark authentication check; no records are created/deleted.

Tests the app just as a browser does: obtains CSRF cookies, logs in,
reopens the client with the same cookies (browser reload), and requests
resident/admin endpoints. Credentials are read interactively, not logged.
"""
import getpass
import http.cookiejar
import json
import sys
import urllib.error
import urllib.request
from urllib.parse import urlparse

BASE = "http://localhost:8088"
JAR = http.cookiejar.CookieJar()


def request(client, path, method="GET", payload=None, csrf=False):
    headers = {"Accept": "application/json"}
    body = None
    if payload is not None:
        body = json.dumps(payload).encode("utf-8")
        headers["Content-Type"] = "application/json"
    if csrf:
        token = next((cookie.value for cookie in JAR if cookie.name == "XSRF-TOKEN"), None)
        if token:
            headers["X-XSRF-TOKEN"] = token
        else:
            print("  ! XSRF-TOKEN cookie missing; POST/DELETE may be denied")
    req = urllib.request.Request(BASE + path, method=method, data=body, headers=headers)
    try:
        with client.open(req, timeout=10) as res:
            raw = res.read()
            return res.status, json.loads(raw.decode("utf-8")) if raw else None
    except urllib.error.HTTPError as exc:
        raw = exc.read()
        try:
            error = json.loads(raw.decode("utf-8"))
            return exc.code, {"message": error.get("message", "Request rejected")}
        except (ValueError, UnicodeError, AttributeError):
            return exc.code, {"message": "Request rejected"}
    except urllib.error.URLError as exc:
        print("Connection failed: could not reach " + BASE)
        sys.exit(2)


def show(description, status, expected, details=None):
    verdict = "PASS" if status in expected else "FAIL"
    print(f"  {verdict} {description}: HTTP {status} (expected {', '.join(map(str, expected))})")
    if verdict == "FAIL" and isinstance(details, dict):
        print("       " + str(details.get("message", "Check backend logs / Network tab")))
    return verdict == "PASS"


def main():
    if urlparse(BASE).hostname not in ("localhost", "127.0.0.1"):
        raise SystemExit("This script is for local development only.")
    print("RePark session/CSRF smoke test (your password is never printed or saved)")
    email = input("Account email: ").strip()
    password = getpass.getpass("Password: ")
    client = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(JAR))
    ok = True
    status, result = request(client, "/api/auth/csrf")
    ok = show("initial CSRF handshake", status, (200,), result) and ok
    if status != 200:
        sys.exit(1)
    status, result = request(client, "/api/auth/login", "POST", {"email": email, "password": password}, csrf=True)
    ok = show("login", status, (200,), result) and ok
    if status != 200:
        sys.exit(1)
    role = result.get("role") if isinstance(result, dict) else None
    print("  Account role: " + (str(role) if role else "unknown"))
    has_session = any(cookie.name == "REPARK_SESSION" for cookie in JAR)
    print("  " + ("PASS" if has_session else "FAIL") + " REPARK_SESSION cookie received")
    ok = has_session and ok
    # A new opener with the same cookie jar is analogous to a page reload.
    reloaded = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(JAR))
    status, result = request(reloaded, "/api/auth/csrf")
    ok = show("CSRF handshake after refresh", status, (200,), result) and ok
    for path in ("/api/auth/me", "/api/spots", "/api/availability/mine", "/api/reservations/mine"):
        status, result = request(reloaded, path)
        ok = show("GET " + path, status, (200,), result) and ok
    # Deliberately invalid data must be rejected as 400 AFTER auth and CSRF
    # validation, making this a non-destructive write-permission probe.
    status, result = request(reloaded, "/api/availability", "POST", {}, csrf=True)
    ok = show("POST invalid availability (no data changed)", status, (400,), result) and ok
    if role == "ADMIN":
        for path in ("/api/admin/overview", "/api/admin/spots", "/api/admin/residents"):
            status, result = request(reloaded, path)
            ok = show("GET " + path, status, (200,), result) and ok
        status, result = request(reloaded, "/api/admin/spots", "POST", {}, csrf=True)
        ok = show("POST invalid admin space (no data changed)", status, (400,), result) and ok
    print("\n" + ("All checks passed; investigate the browser if the UI still fails." if ok else
                    "Some checks failed. Share the HTTP status lines above, not your password or cookies."))
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
