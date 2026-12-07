# RePark 🚗

**A better way to share the parking spots in your building.**

You know that awkward "Where can I park when I come over?" question? RePark is a simple answer to it. Neighbors can share their parking spots when they're away, and other residents can reserve that free time for their visitors. No group chats, no guessing, and no accidentally blocking someone's spot.

It's a small, private web app built for apartment buildings. The idea is to keep things easy enough that anyone in the building can use it, even if they aren't particularly into technology.

## What can it do?

**For residents:**

- See which parking spots are free and for how long.
- Share your assigned spot for a specific date and time.
- Reserve an available spot for a visitor, including shorter time slots.
- Check your bookings and cancel one when plans change.
- See updates automatically when someone shares, books, or cancels a spot. No refreshing needed.

**For the building administrator:**

- Add and edit parking spots, and archive spots that are no longer in use.
- Assign parking spots to their owners.
- Invite residents using one-time codes.
- See a quick overview of spots, residents, and upcoming bookings.

The interface works on desktop and phones. Confirmations use in-app dialogs, and the admin page has its own mobile layout.

## What's under the hood?

| Part | Stack |
| --- | --- |
| Frontend | Angular 21 + TypeScript |
| Backend | Java 21 + Spring Boot 4.1 |
| Database | PostgreSQL 17 + Flyway |
| Live updates | Server-Sent Events (SSE), with a reconnect fallback |
| Local hosting | Docker Compose + Nginx |

## Run it on your computer

You'll need [Docker Desktop](https://www.docker.com/products/docker-desktop/) (or Docker Engine with Compose).

**1. Set up your local configuration.**

```bash
cp .env.example .env
```

Open `.env` and replace the example values. The database passwords should all be different. You'll also need **two separate encryption keys**; generate each one with:

```bash
openssl rand -base64 32
```

Put one result in `EMAIL_ENCRYPTION_KEY` and the other in `EMAIL_LOOKUP_KEY`. Choose an `ADMIN_EMAIL` and an `ADMIN_PASSWORD` that's at least 12 characters long (and no longer than 72 UTF-8 bytes).

**2. Start RePark.**

```bash
sh scripts/start-local.sh
```

This starts PostgreSQL, makes sure the database accounts exist, and builds the backend and frontend. It also works with an existing database volume without wiping it.

**3. Open the app.**

Go to **http://localhost:8088** and sign in with the admin details you chose in `.env`.

To check whether everything started correctly:

```bash
sh scripts/check-local.sh
```

If you prefer the usual Docker commands, `docker compose up -d --build` works for a freshly initialized database, too.

### Try it with a couple of accounts

1. Sign in as the admin and add a parking space, such as `A-01`.
2. Generate an invite and register a resident account with it.
3. Assign `A-01` to that resident.
4. Log in as the resident and share the spot for a time when it's free.
5. Log in with a second resident account, find the spot, and make a reservation.

Keep both accounts open in different browser sessions. You'll see parking changes appear automatically in the other session.

### Test it on your phone

Keep your phone and laptop on the **same Wi-Fi**. On a Mac, you can usually find the laptop's local IP with:

```bash
ipconfig getifaddr en0
```

Open `http://YOUR_MAC_IP:8088` in your phone's browser. The laptop needs to stay awake and Docker needs to stay running. Use test accounts on a trusted local network: this setup uses HTTP, not HTTPS.

## Working on the code

For frontend development, you can run Angular separately:

```bash
# Terminal 1, from the project root
sh scripts/start-local.sh  # Or start just db + api if they're already set up

# Terminal 2
cd frontend
npm install
npm start
```

The Angular dev server runs at **http://localhost:4200** and forwards API requests to the backend through its dev proxy. Saving frontend files reloads the page automatically.

For the backend you'll need **Java 21** and **Maven 3.9+**. The Spring Boot project lives in `backend/`; PostgreSQL and the required environment variables are configured in `compose.yaml` and `.env.example`.

Run the checks locally with:

```bash
cd frontend && npm install && npm run build
cd ../backend && mvn test
```

GitHub Actions also checks the frontend build and backend tests on pushes and pull requests.

> **Dependency note:** There's no npm lockfile in this source archive. After your first successful `npm install`, commit the generated `frontend/package-lock.json` so future installs stay consistent.

## A few rules built into the app

- Only the owner of a spot can mark it as free.
- You can't reserve your own spot.
- You can't book a time that's already taken.
- Availability can't be withdrawn while a future active booking depends on it.
- Removing a parking spot archives it rather than erasing its history.
- Parking information is only visible after signing in.

When a parking spot changes, the server sends a small event and the browser fetches the latest information. The event itself doesn't contain account information. If the connection drops, the app reconnects and temporarily checks for changes automatically.

## Keeping accounts and data safe

RePark uses BCrypt password hashes (not reversible password encryption), encrypted email addresses at rest, separate database roles, invitation-based registration, session cookies, CSRF protection, and database checks that prevent overlapping bookings.

This is still a project that needs more work before being opened to the public. In particular, a real deployment needs **HTTPS, email verification, password recovery, proper backups, monitoring, and a security/privacy review**. Don't put real residents' data into an internet-facing instance without that work.

**Never commit `.env` to GitHub.** The `.gitignore` already excludes it. Also, don't change your email encryption keys after creating accounts unless you have a proper migration plan—you could lose access to existing account records.

## Project layout

```text
repark/
├── frontend/               Angular app, styles, and Nginx config
├── backend/                Spring Boot API, authentication, and tests
├── database/init/          PostgreSQL role setup
├── scripts/                Local setup and troubleshooting helpers
├── docs/                   Design notes and troubleshooting
├── .github/                CI checks and dependency updates
├── compose.yaml            Docker services
└── .env.example            Template for local configuration
```

More details are in [the design notes](docs/DESIGN.md) and [the troubleshooting guide](docs/TROUBLESHOOTING.md).

## Putting it on GitHub

Create an empty repository on GitHub, then run these commands from the `repark` folder:

```bash
git init
git add .
git commit -m "Initial RePark release"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/YOUR_REPO.git
git push -u origin main
```

Replace `YOUR_USERNAME` and `YOUR_REPO` with your own details. Before making the repo public, check `git status` and `git diff --cached --name-only` to make sure no personal files or secrets are staged.

---

*RePark is still evolving. The goal is simple: make it easier for neighbors to share the spaces they already have.*
