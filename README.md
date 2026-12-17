# AI Trip Planner

Spring Boot 3.5 / Java 21 backend with integrated frontend (Vite + Vanilla JS), PostgreSQL, Flyway migrations, and stateless JWT authentication. The core product ERD is in [docs/erd.md](docs/erd.md).

## Features

- **Authentication**: JWT access/refresh tokens with rotation, guest sessions
- **Places**: Search 30+ seeded Hanoi places (landmarks, food, cafes, entertainment) + custom places
- **Trip Buckets**: Guest & user buckets with must-visit flags, notes, drag-drop reorder
- **AI Planning**: Gemini-powered stop ordering & add/remove suggestions with Vietnamese reasons
- **Itinerary**: Deterministic scheduling (Haversine + opening hours), timeline, Google Maps route
- **Sharing**: Public read-only links for finalized trips
- **Frontend**: SoftUI Dashboard design system with animations, dark/light themes, PWA support

## Run with Docker Compose

1. Copy `.env.example` to `.env`.
2. Set `POSTGRES_PASSWORD` and create a fresh Base64 JWT key (at least 32 random
   bytes). In PowerShell:

   ```powershell
   $bytes = New-Object byte[] 32
   $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
   $rng.GetBytes($bytes)
   [Convert]::ToBase64String($bytes)
   ```

   Put the resulting value in `.env` as `JWT_SECRET`. Do not commit `.env`.
3. (Optional) Add Google Maps API key to `frontend/.env`:
   ```
   VITE_GOOGLE_MAPS_API_KEY=your_key_here
   ```
4. Start the application and database:

   ```powershell
   docker compose up --build
   ```

Flyway applies `V1` (core trip schema), `V2` (hashed refresh-token allowlist),
`V3` (stop waiting/opening-hours estimate fields), `V4` (30 Hanoi seed
places), and `V5` (trip-local plan overrides and durable suggestion decisions).
Hibernate validates mapped tables; it does not generate schema.

The V4 coordinates are sourced from OpenStreetMap via Photon; attribution is
due to OpenStreetMap contributors (ODbL). OSM object IDs are recorded in each
place description. Visit durations and prices in VND are planning estimates;
opening times are deliberately `NULL` until verified.

The standalone frontend is in [frontend/](frontend/). Run it with `cd frontend
&& npm install && npm run dev`; Vite proxies `/api` to `http://localhost:8080`
for local development. Set `VITE_API_BASE_URL` to the backend origin when
building a separately hosted frontend, and set the backend's
`CORS_ALLOWED_ORIGINS` to that frontend origin. The interactive API
documentation remains at `http://localhost:8080/swagger-ui/index.html`, with
the OpenAPI document at `/v3/api-docs`.

## Authentication API

All responses use `ApiResponse<T>` with `success`, `message`, `data`, and
`timestamp`. Request validation errors and handled application/security errors
use the same envelope.

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/v1/auth/register` | Create an account and issue access/refresh tokens |
| `POST` | `/api/v1/auth/login` | Authenticate and issue access/refresh tokens |
| `POST` | `/api/v1/auth/refresh` | Rotate a refresh token and issue a new pair |
| `POST` | `/api/v1/auth/logout` | Revoke the supplied refresh token (idempotent) |
| `GET` | `/api/v1/auth/me` | Verify the access token and return the current account |
| `GET` | `/api/v1/places` | Public, paginated place search |
| `GET` | `/api/v1/places/{id}` | Public place details |
| `POST` | `/api/v1/places` | Create a custom pinned place (JWT required) |
| `PUT` | `/api/v1/places/{id}` | Update an owned custom place (JWT required) |
| `DELETE` | `/api/v1/places/{id}` | Delete an owned custom place (JWT required) |
| `GET` | `/api/v1/trip-bucket` | Get account bucket or create/read a guest bucket |
| `POST` | `/api/v1/trip-bucket/items` | Add or update a selected place |
| `PUT` | `/api/v1/trip-bucket/items/{placeId}` | Update must-visit flag and note |
| `DELETE` | `/api/v1/trip-bucket/items/{placeId}` | Remove a selected place |
| `POST` | `/api/v1/trip-bucket/sync` | Merge guest bucket into signed-in account (JWT required) |
| `POST` | `/api/v1/trips` | Create a trip draft with constraints |
| `GET` | `/api/v1/trips` | List trips belonging to the account or guest session |
| `GET` | `/api/v1/trips/{id}` | Get an owned trip |
| `PUT` | `/api/v1/trips/{id}/constraints` | Update origin, start time, budget, mode, and pace |
| `POST` | `/api/v1/trips/{id}/calculate` | Recalculate deterministic route/time estimates |
| `GET` | `/api/v1/trips/{id}/itinerary` | Read the saved itinerary without recalculating it |
| `POST` | `/api/v1/trips/{id}/optimize` | Ask Gemini to order existing stops, then recalculate estimates |
| `PUT` | `/api/v1/trips/{id}/stops` | Reorder all stops and set per-stop visit durations |
| `POST` | `/api/v1/trips/{id}/finalize` | Finalize and lock an optimized itinerary |
| `POST` | `/api/v1/trips/{id}/share` | Create or retrieve a public link (finalized trips only) |
| `DELETE` | `/api/v1/trips/{id}/share` | Revoke the public link |
| `GET` | `/api/v1/shared-trips/{token}` | Read a public, read-only itinerary snapshot |
| `POST` | `/api/v1/trips/{id}/suggestions` | Generate pending `ADD_STOP` / `REMOVE_STOP` suggestions |
| `GET` | `/api/v1/trips/{id}/suggestions` | List pending and decided suggestions |
| `POST` | `/api/v1/trips/{id}/suggestions/{suggestionId}/decision` | Accept or reject a suggestion |

Example registration:

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"huy@example.com","password":"correct-horse-123","displayName":"Huy"}'
```

Send the returned `data.tokens.accessToken` as `Authorization: Bearer <token>`
to `/api/v1/auth/me`. Refresh tokens are signed JWTs, stored only as SHA-256
hashes, and rotated atomically; the previous token cannot be reused.

AI optimization uses Gemini structured output and requires `GEMINI_API_KEY`
in `.env`. `GEMINI_MODEL` and `GEMINI_BASE_URL` are configurable. The model
receives trip start time, budget, pace, transport mode, and each selected
place's ID, name, category, visit duration, known opening hours, timezone, and
must-visit flag, plus backend-estimated travel costs among the origin and
selected places. Raw coordinates, personal notes, and calculated schedule
timestamps are not sent. Gemini returns only an ordering of the supplied place
IDs; the backend validates that it contains every selected place exactly once,
then recalculates distances, opening-hour waits, planned times, and over-budget
warnings. If no API key is configured, this endpoint returns `503`;
deterministic `/calculate` remains available.

Suggestion generation requires a calculated itinerary. The backend filters
`ADD_STOP` candidates to real database places within a 2 km route corridor and
only offers an insertion when the candidate's known opening hours and estimated
added time fit the remaining budget. `REMOVE_STOP` candidates never include
must-visit stops. Suggestion requests include the existing planned stop times
and candidate details, but no raw coordinates or personal notes. At most five
suggestions are persisted as `PENDING` per generation. Accepting a suggestion
updates only that trip's effective place selection, recalculates the itinerary
atomically, and leaves the shared bucket and other drafts unchanged. Decisions
are retained in the suggestion history; pending suggestions for the changed
route are discarded.

List suggestions with `GET /api/v1/trips/<trip-id>/suggestions`, then decide
using `POST /api/v1/trips/<trip-id>/suggestions/<suggestion-id>/decision` and a
JSON body of `{"decision":"ACCEPT"}` or `{"decision":"REJECT"}`. Rejections
leave the itinerary untouched.

Generate suggestions for a calculated trip using either its JWT owner or the
guest session key:

```bash
curl -X POST http://localhost:8080/api/v1/trips/<trip-id>/suggestions \
  -H "Authorization: Bearer <access-token>"
```

Place search supports `category` (`LANDMARK`, `FOOD`, `CAFE`,
`ENTERTAINMENT`), exact `city`/`district`, substring `q`, and `page`/`size`
(maximum 100). Create/update requests validate coordinates, timezone, positive
visit duration, estimated price in VND, and paired opening/closing times.
Creating a place through the API always marks it custom; only its creator may
edit or delete it. Deletion is rejected if the place is already referenced by a
bucket or trip.

Example public search:

```bash
curl "http://localhost:8080/api/v1/places?category=CAFE&city=Hanoi&page=0&size=20"
```

Example pinned-place request (use the access token from login/register):

```bash
curl -X POST http://localhost:8080/api/v1/places \
  -H "Authorization: Bearer <access-token>" \
  -H "Content-Type: application/json" \
  -d '{"name":"Cafe demo","category":"CAFE","address":"Hoan Kiem, Hanoi","city":"Hanoi","district":"Hoan Kiem","timezoneId":"Asia/Ho_Chi_Minh","latitude":21.0285,"longitude":105.8542,"averageVisitMinutes":60,"openTime":"08:00:00","closeTime":"22:00:00","estimatedPrice":50000}'
```

For guest planning, call `GET /api/v1/trip-bucket` without authentication.
The response contains a random `data.sessionKey`; retain it and send it as
`X-Session-Key` on later guest bucket requests. The key is a bearer credential
for that guest bucket. After login, call `POST /api/v1/trip-bucket/sync` with
both the access token and guest session key. Items are unioned, must-visit flags
are combined with logical OR, and an existing account note takes precedence
over the guest note. Guest trip drafts are transferred to the account and
associated with its bucket. The guest bucket is deleted in the same transaction
after a successful merge.

Add a place with `POST /api/v1/trip-bucket/items` and body
`{"placeId":"<place-uuid>","mustVisit":true,"note":"Book ahead"}`. Use
`PUT /api/v1/trip-bucket/items/{placeId}` to replace that item's preferences,
and `DELETE` on the same path to remove it. Adding an existing place updates
its preferences rather than creating a duplicate.

Create a draft with `POST /api/v1/trips`. A guest must send the same
`X-Session-Key` from the bucket response; a logged-in user sends the access
token. `startDatetime` must be ISO-8601 with an explicit UTC offset, such as
`2026-12-20T08:30:00+07:00`; it is stored as a UTC instant. `budgetMinutes`
must be positive, and `transportMode` is one of `MOTORBIKE`, `CAR`, or
`WALK_TAXI`; pace is `RELAXED`, `BALANCED`, or `INTENSIVE`.

`POST /api/v1/trips/{id}/calculate` applies the current bucket selection plus
trip-local accepted overrides, then recalculates travel, waiting, visit, total
duration, and over-time values. When the selected places are unchanged, it
preserves the current itinerary order; otherwise it uses the effective
selection order. It checks each place's opening window in that place's
timezone; places with unknown hours are not delayed, and a visit too long for
its opening window is returned as a conflict rather than silently treated as
available. The deterministic fallback uses Haversine distance multiplied by
1.3 as a road-distance approximation and fixed urban speeds of 25 km/h
(motorbike), 20 km/h (car), and 18 km/h (`WALK_TAXI`). It estimates only the
origin-to-stops legs, not a return trip; these values are estimates, not OSRM
road routing.

After calculating or AI-optimizing a trip, update its complete stop order and
per-stop visit durations with `PUT /api/v1/trips/<trip-id>/stops`; each entry
contains the existing `stopId` and a positive `visitDurationMinutes`. The
backend rejects omitted, duplicated, or stale stop IDs and recalculates every
later stop's planned time and the trip totals. Durations remain trip-specific
when the itinerary is recalculated.

Call `POST /api/v1/trips/<trip-id>/finalize` after reviewing the estimate to
move an `OPTIMIZED` trip with at least one stop to `FINALIZED`. This is the
user's explicit confirmation, so known over-budget/opening-hours warnings do
not block finalization. A finalized trip cannot have its constraints, stop
order, durations, or calculated itinerary changed.

Create a public link only after finalizing the trip. The returned share token
is a random 256-bit bearer credential; keep it private if the itinerary should
not be public. The public response includes the trip schedule and map
coordinates, but excludes account identity, bucket/session credentials,
private stop notes, and AI suggestion history.

```bash
curl -X POST http://localhost:8080/api/v1/trips/<trip-id>/share \
  -H "Authorization: Bearer <access-token>"

curl http://localhost:8080/api/v1/shared-trips/<share-token>
```

The web UI builds a view link as `http://localhost:8080/?share=<share-token>`.
Visitors can view the finalized schedule and map or print/save it as PDF.

```bash
curl -X PUT http://localhost:8080/api/v1/trips/<trip-id>/stops \
  -H "Authorization: Bearer <access-token>" \
  -H "Content-Type: application/json" \
  -d '{"stops":[{"stopId":"<second-stop-id>","visitDurationMinutes":75},{"stopId":"<first-stop-id>","visitDurationMinutes":120}]}'

curl -X POST http://localhost:8080/api/v1/trips/<trip-id>/finalize \
  -H "Authorization: Bearer <access-token>"
```

## Local Development

### Backend Only
Set `DB_PASSWORD` and `JWT_SECRET` in the process environment, ensure PostgreSQL
is available at `DB_URL`, then run with the included Maven Wrapper:

```powershell
.\mvnw.cmd spring-boot:run
```

The database defaults target localhost:5432. Access token lifetime defaults to
15 minutes and refresh token lifetime to 7 days; both can be configured using
the `JWT_ACCESS_TOKEN_TTL` and `JWT_REFRESH_TOKEN_TTL` environment variables.

### Full Stack (Frontend + Backend)

1. Start PostgreSQL (Docker):
   ```bash
   docker compose up -d db
   ```

2. Start backend:
   ```bash
   .\mvnw.cmd spring-boot:run
   ```

3. In a separate terminal, start frontend dev server:
   ```bash
   cd frontend
   cp .env.example .env
   # Edit .env with your Google Maps API key
   npm install
   npm run dev
   ```

   Frontend runs at `http://localhost:5173`, proxies `/api` to `http://localhost:8080`.

### Project Structure
```
ai-trip-planner-be/
├── backend/                 # Spring Boot application
│   ├── src/main/java/...    # Domain-driven packages (auth, bucket, place, trip, user)
│   ├── src/main/resources/
│   │   ├── db/migration/    # Flyway SQL migrations (V1-V4)
│   │   ├── static/          # Built frontend assets (copied by maven-resources-plugin)
│   │   └── application.yml
│   └── pom.xml
├── frontend/                # Vite + Vanilla JS SPA
│   ├── src/
│   │   ├── css/             # Design system (theme, motion, components, layout, pages)
│   │   ├── js/
│   │   │   ├── api.js       # API client with auth refresh
│   │   │   ├── router.js    # SPA router with page transitions
│   │   │   ├── theme.js     # Theme manager (dark/light, accents)
│   │   │   ├── motion.js    # Animation engine (WAAPI)
│   │   │   ├── components.js # Reusable UI components
│   │   │   ├── maps.js      # Google Maps integration
│   │   │   ├── main.js      # App entry point
│   │   │   └── pages/       # Page components (dashboard, places, bucket, itinerary, account)
│   │   └── assets/
│   ├── index.html
│   ├── package.json
│   ├── vite.config.js
│   └── .env.example
├── docker-compose.yml
├── .env.example
└── README.md
```

The database defaults target localhost:5432. Access token lifetime defaults to
15 minutes and refresh token lifetime to 7 days; both can be configured using
the `JWT_ACCESS_TOKEN_TTL` and `JWT_REFRESH_TOKEN_TTL` environment variables.

## VPS deployment (Ubuntu)

The Compose stack publishes PostgreSQL and the application only on
`127.0.0.1`. Keep both ports private and put an HTTPS reverse proxy in front
of the application.

1. Install Docker Engine and the Docker Compose plugin on a supported Ubuntu
   LTS release. Allow SSH, HTTP, and HTTPS in the VPS firewall; do not open
   ports `5432` or `8080` to the internet.
2. Clone the repository, copy `.env.example` to `.env`, and set unique
   database credentials plus a strong Base64 JWT key. On Ubuntu, create a key
   with `openssl rand -base64 48`. Set `CORS_ALLOWED_ORIGINS` to the exact
   trusted web origins; do not use `*`.
3. Start and inspect the services:

   ```bash
   docker compose up -d --build
   docker compose ps
   docker compose logs --tail=100 app
   ```

4. Install Nginx and Certbot, configure the domain to proxy to
   `http://127.0.0.1:8080`, and issue a TLS certificate. A minimal Nginx
   location is:

   ```nginx
   location / {
       proxy_pass http://127.0.0.1:8080;
       proxy_http_version 1.1;
       proxy_set_header Host $host;
       proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
       proxy_set_header X-Forwarded-Proto $scheme;
   }
   ```

   Use `sudo certbot --nginx -d planner.example.com` to configure HTTPS and
   automatic certificate renewal. The frontend, API, Swagger UI, and public
   itinerary links all use the same origin.
5. Before upgrading, take a PostgreSQL backup. Flyway applies pending
   migrations on app startup; check the app logs and verify `/` and
   `/swagger-ui/index.html` through the HTTPS domain after deployment.

Do not commit `.env` or paste its secrets into logs or support requests.
Back up the database volume separately from the application container; a
container rebuild does not replace a tested database backup.
