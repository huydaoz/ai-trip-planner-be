# AI Trip Planner Frontend

Standalone Vite frontend for the AI Trip Planner Spring Boot API.

## Local development

1. Start the backend and PostgreSQL from the repository root.
2. From this directory, install dependencies and start Vite:

   ```sh
   npm install
   npm run dev
   ```

3. Open `http://localhost:5173`. Vite proxies `/api`, `/v3`, and `/swagger-ui`
   to `http://localhost:8080`.

To use a different local backend, set `API_PROXY_TARGET` in `.env.local`.

## Separate deployment

Build the static site with:

```sh
npm run build
```

Set `VITE_API_BASE_URL` to the public Spring Boot origin before building (for
example, `https://api.example.com`). Deploy the generated `dist/` directory to
a static host. Set the backend's `CORS_ALLOWED_ORIGINS` to the exact frontend
origin. Only public origins belong in these settings; never put database,
JWT, or Gemini secrets in frontend environment variables.
