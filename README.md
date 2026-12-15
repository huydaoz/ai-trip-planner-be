# AI Trip Planner Backend

Spring Boot 3.5 / Java 21 backend, PostgreSQL, Flyway migrations, and stateless
JWT authentication. The core product ERD is in [docs/erd.md](docs/erd.md).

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
3. Start the application and database:

   ```powershell
   docker compose up --build
   ```

Flyway applies `V1` (core trip schema) and `V2` (hashed refresh-token
allowlist). Hibernate validates mapped tables; it does not generate schema.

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

Example registration:

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"huy@example.com","password":"correct-horse-123","displayName":"Huy"}'
```

Send the returned `data.tokens.accessToken` as `Authorization: Bearer <token>`
to `/api/v1/auth/me`. Refresh tokens are signed JWTs, stored only as SHA-256
hashes, and rotated atomically; the previous token cannot be reused.

## Local development

Set `DB_PASSWORD` and `JWT_SECRET` in the process environment, ensure PostgreSQL
is available at `DB_URL`, then run with the included Maven Wrapper:

```powershell
.\mvnw.cmd spring-boot:run
```

The database defaults target localhost:5432. Access token lifetime defaults to
15 minutes and refresh token lifetime to 7 days; both can be configured using
the `JWT_ACCESS_TOKEN_TTL` and `JWT_REFRESH_TOKEN_TTL` environment variables.
