# AssistiveConnect

**An accessibility and emergency-assistance platform for specially-abled users: one-tap SOS with location, caregiver matching, and an interface that adapts to the person using it.**

[![CI](../../actions/workflows/ci.yml/badge.svg)](../../actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.4-brightgreen)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Neon-blue)

**Live demo:** https://assistiveconnect.onrender.com

> The demo runs on free hosting. If nobody has visited for a while the first load can take up to two minutes while the server wakes up; after that it is fast.

---

## Why this project

People with visual, hearing, mobility or speech impairments often need help quickly and in a form they can actually use. AssistiveConnect lets a user:

- trigger an **SOS** that records their location and alerts their emergency contacts,
- **request assistance** (mobility, medical, shopping, transport...) and have a **caregiver** accept and complete it,
- save **accessibility preferences** (text size, high contrast, screen reader, voice input) that are applied across the whole app,

while caregivers and admins get their own workflows. It is built **mobile-first**, because most users will be on a phone, and installs as an app (PWA).

## Features

**For users**
- One-tap SOS with browser geolocation, a Google Maps link, history, and "mark resolved"
- Emergency contacts: add, edit, delete, mark a primary contact
- Assistance requests with live status (`PENDING → ASSIGNED → IN_PROGRESS → COMPLETED`, or `CANCELLED`)
- Accessibility profile: disability type, text size, high contrast, screen reader mode, voice input, notes for caregivers
- Notification history with delivery status (`PENDING`, `SENT`, `FAILED`)

**For caregivers**
- Dashboard counts and the queue of pending requests
- Accept a request, move it to in progress, complete it
- View the requester's contact details, accessibility needs and emergency contacts, **only while the request is active and assigned to them**

**For admins**
- List users and change roles (an admin cannot change their own role)

**Accessibility and mobile experience**
- Text size (medium / large / extra large) and a high-contrast theme, applied instantly on every page and remembered per device
- Read-aloud summary and spoken status messages (Web Speech API, text-to-speech)
- Voice input for text fields (Web Speech API, speech-to-text; Chrome and Edge)
- Skip-to-content link, visible keyboard focus, labelled controls, `aria-live` status messages, 44px tap targets
- Installable PWA with a web manifest and service worker (`/api` calls are never cached)

## Architecture

```mermaid
flowchart LR
    B["Browser / installed PWA<br/>HTML + CSS + JS + Bootstrap"] -->|"HTTPS + JWT"| F["Spring Security<br/>JwtAuthFilter"]
    F --> C["REST controllers"]
    C --> S["Services<br/>(business rules)"]
    S --> R["Spring Data JPA<br/>repositories"]
    R --> D[("PostgreSQL<br/>Neon")]
    S -->|"event after commit"| N["NotificationDispatcher<br/>(async)"]
    N --> E["Brevo email API<br/>or log / SMTP"]
```

A request flows **Controller → Service → Repository → Database**. Entities never leave the service layer: controllers exchange DTOs, so fields such as the password hash can never leak into a response.

### Notifications

When an SOS is triggered, the service saves one `notification` row per emergency contact as `PENDING` and publishes an event. A listener runs **after the database transaction commits**, sends the alert on a background thread, then records `SENT` or `FAILED`. A mail outage therefore can never delay or break the SOS itself. The sending channel is chosen by one setting (`app.notifications.mode`): `log`, `email` (SMTP) or `brevo` (HTTPS API).

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 17, Spring Boot 3.3.4, Spring Web, Spring Data JPA / Hibernate, Bean Validation, Lombok |
| Security | Spring Security, JWT (JJWT 0.12.6, HS256), BCrypt, role-based access |
| Database | PostgreSQL (Neon in production) |
| Frontend | HTML, CSS, vanilla JavaScript (`fetch`, async/await), Bootstrap 5.3.3, PWA |
| Browser APIs | Geolocation, Web Speech (synthesis and recognition), Service Worker |
| Notifications | Brevo transactional email API (production), SMTP, console log |
| Testing | JUnit 5, Mockito, AssertJ, Spring MockMvc, H2 (in-memory, tests only) |
| Build / CI / hosting | Maven, Docker (multi-stage), GitHub Actions, Render |

## Security design

- **Passwords** are hashed with BCrypt; **JWTs** are signed (HS256) with a secret that comes from an environment variable and expire after 24 hours.
- **Roles:** `USER`, `CAREGIVER`, `ADMIN`. Registration **always** creates a `USER`, even if the request asks for more. Only an admin can promote someone.
- **Data ownership:** every query is scoped to the logged-in user (for example `findByIdAndRequesterId`), and the user always comes from the token, never from a URL parameter. Another user's record simply returns "not found".
- **Caregiver privacy:** requester details are available only for a request that is assigned to that caregiver and still active.
- **Invalid or expired tokens** return a clean `401` JSON response, not a server error.
- **Validation** on all inputs; a global exception handler returns consistent error JSON.
- **Frontend:** user-supplied text is rendered with `textContent`, never as HTML. The auth header is not sent to `/api/auth/*`.
- **Secrets** (database password, JWT secret, mail keys) are never in the repository; they are provided as environment variables.

## API reference

Send `Authorization: Bearer <token>` on everything except `/api/auth/*`. Errors look like `{ "message": "..." }`, or `{ "errors": { "field": "message" } }` for validation failures.

| Method and path | Role | Purpose |
|---|---|---|
| `POST /api/auth/register` | public | Register (always role USER); returns token |
| `POST /api/auth/login` | public | Log in; returns `{token, email, name, role}` |
| `GET / PUT / DELETE /api/users/profile` | any | Own accessibility profile |
| `GET / POST /api/contacts` | any | List / add emergency contacts |
| `PUT / DELETE /api/contacts/{id}` | any | Update / delete own contact |
| `POST /api/requests` | any | Create an assistance request |
| `GET /api/requests` | any | Own requests, newest first |
| `PATCH /api/requests/{id}/cancel` | any | Cancel own pending or assigned request |
| `GET /api/caregiver/requests/pending` | caregiver, admin | Open requests |
| `GET /api/caregiver/requests` | caregiver, admin | Requests assigned to me |
| `GET /api/caregiver/requests/dashboard` | caregiver, admin | Counts per status |
| `POST /api/caregiver/requests/{id}/accept` | caregiver, admin | Accept a pending request |
| `PATCH /api/caregiver/requests/{id}/status` | caregiver, admin | Set `IN_PROGRESS` or `COMPLETED` |
| `GET /api/caregiver/requests/{id}/requester` | caregiver, admin | Requester details (active requests only) |
| `POST /api/emergency/sos` | any | Trigger SOS (optional `latitude`, `longitude`, `message`) |
| `GET /api/emergency/events` | any | Own SOS history |
| `PATCH /api/emergency/events/{id}/resolve` | any | Resolve own SOS |
| `GET /api/notifications` | any | Own notification history |
| `GET /api/admin/users` | admin | List users |
| `PATCH /api/admin/users/{id}/role` | admin | Change a user's role |

## Database

Tables are created by Hibernate: `app_user`, `accessibility_profile`, `emergency_contact`, `assistance_request`, `emergency_event`, `notification`.

## Testing and CI

- **21 automated tests**
  - 11 service tests (Mockito) covering the request lifecycle, cancellation rules, caregiver status rules and the privacy rule
  - 10 integration tests (MockMvc) covering no token, invalid token, role restrictions, registration rules, and one user being unable to read or change another user's data
- Integration tests run against an in-memory H2 database, so they never touch real data.
- GitHub Actions runs `mvn verify` on every push and pull request.

```bash
mvn verify
```

## Run it locally

**Requirements:** JDK 17 or newer, Maven, PostgreSQL.

1. Create a database named `assistiveconnect`.
2. Set environment variables (never commit these):

| Variable | Required | Purpose |
|---|---|---|
| `DB_PASSWORD` | yes | Database password (default `postgres`) |
| `JWT_SECRET` | yes | Random string of 32+ bytes |
| `DB_URL`, `DB_USERNAME` | no | Override the default local Postgres connection |
| `NOTIFICATION_MODE` | no | `log` (default), `email` or `brevo` |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | email mode | SMTP login (for example a Gmail app password) |
| `BREVO_API_KEY`, `MAIL_FROM` | brevo mode | Brevo API key and a verified sender address |
| `SHOW_SQL` | no | `false` to silence SQL logging |
| `PORT` | no | HTTP port (default 8080) |

Generate a JWT secret:

```bash
openssl rand -base64 48
```

3. Start the app and open http://localhost:8080:

```bash
mvn spring-boot:run
```

4. To create the first admin, register normally, then run:

```sql
UPDATE app_user SET role = 'ADMIN' WHERE email = 'you@example.com';
```

An admin can then promote others from the admin page.

### Docker

```bash
docker build -t assistiveconnect .
docker run -p 8080:8080 -e DB_URL=... -e DB_USERNAME=... -e DB_PASSWORD=... -e JWT_SECRET=... assistiveconnect
```

## Deployment

The live demo runs entirely on free tiers:

- **App (backend and frontend together):** Render, from the Dockerfile
- **Database:** Neon serverless PostgreSQL
- **Email:** Brevo transactional API (free hosts block SMTP ports, hence the HTTPS sender)
- **CI:** GitHub Actions

## Project structure

```
src/main/java/com/assistiveconnect/
  controller/    REST endpoints
  service/       business rules, transactions
  repository/    Spring Data JPA interfaces
  entity/        JPA entities and enums
  dto/           request and response objects
  security/      JWT service, auth filter, user details
  config/        Spring Security configuration
  exception/     global error handling
  notification/  sender interface, log / SMTP / Brevo senders, async dispatcher
src/main/resources/static/
  index.html, dashboard.html, caregiver.html, admin.html
  js/            api.js, accessibility.js, speech.js, voice.js, page scripts
  css/app.css    text sizes, high contrast, focus styles
  manifest.json, sw.js, icons/   PWA
src/test/        unit and integration tests
```

## Known limitations

- **SMS is not implemented.** Alerts go out by email. The sender interface is built so an SMS provider can be added as a new implementation; real SMS in India also requires DLT registration with the provider.
- **Free hosting:** the server sleeps when idle, so the first request after a quiet period is slow.
- **Email deliverability:** alerts are sent from a free-mail address that cannot be domain-authenticated, so they may land in spam.
- **Desktop location is approximate** (Wi-Fi based); phones with GPS are accurate.
- **Speech recognition** works in Chrome and Edge only.
- **Tokens last 24 hours** with no refresh mechanism, and there is no login rate limiting yet.

## Roadmap

- SMS provider through the existing sender interface
- Refresh tokens and login rate limiting
- Real-time updates for caregivers (WebSocket or server-sent events)
- Map view for active SOS events
- Migrate the frontend to a component framework

## Screenshots

| Sign in | Dashboard with SOS |
|---|---|
| ![Sign in](docs/screenshots/login.png) | ![Dashboard](docs/screenshots/dashboard.png) |

| Caregiver page | High-contrast mode |
|---|---|
| ![Caregiver](docs/screenshots/caregiver.png) | ![High contrast](docs/screenshots/high-contrast.png) |
