# Free presentation deployment

## Recommended: one Vercel project

The root `vercel.json` configures Vercel's **Services** and **Container Runtime** (both currently Beta and available on all plans) to deploy the Vite frontend and existing Spring Boot Docker backend together. The site and API share one Vercel project and domain: `/` serves the website, `/api/*` reaches Spring Boot, and `/actuator/*` reaches its health endpoint.

This no-database mode uses an H2 in-memory database inside each Vercel backend container. You do not need Neon or another database provider. Data is lost when Vercel stops or replaces a container, and separate container instances do not share data. This mode is suitable only for a temporary presentation; it is not dependable storage for sensor history. Persistent readings require an external database provider.

This is a $0 demo setup only while Vercel Hobby's free compute limits are respected. Exceeding them can pause deployments. The Spring service scales down when idle. Expect cold starts and do not treat this configuration as a continuously available or safety-critical sensor system.

### 1. Create the Vercel project

1. Import `anjali595/Autonomous-Safety-Monitoring-AI-for-Industry` from GitHub and select the `main` branch.
2. Set **Root Directory** to `.` (the repository root), not `Frontend` or `backend`.
3. Use the root `vercel.json` configuration. It defines a Vite frontend service and a Spring Boot container service. Do not override it with a single static-site build/output configuration.
4. Before deploying, add these environment variables in **Project Settings → Environment Variables**:

| Variable | Value | Exposure |
|---|---|---|
| `VITE_AUTH_MODE` | `password` | Public frontend build setting |
| `SPRING_PROFILES_ACTIVE` | `vercel-demo` | Backend runtime |
| `PORT` | `8080` | Backend runtime |
| `AUTH_JWT_SECRET` | At least 32 random bytes (for example, a 64-character random value) | Backend secret; never expose to the frontend |
| `SENSOR_INGEST_KEYS` | `plant-a=<long-random-secret>` | Backend secret; needed for hardware |

The frontend defaults to the same-origin `/api/v1` route, which Vercel sends to the backend. The `vercel-demo` profile allows the current `https://industrialguardai-mini.vercel.app` origin by default. If you use another Vercel domain or a custom domain, add `CORS_ALLOWED_ORIGINS` with the exact origin, including `https://` and no trailing slash. Do not add database variables for this no-database configuration. Generate a unique signing key, keep it stable across redeployments and backend instances, and store it only as a Vercel backend environment variable.

The `vercel-demo` profile creates an in-memory database and seeds sites when a container starts. Sign-up stores a BCrypt password hash and login returns a signed access token; protected API routes require that token. Accounts and application data can be lost on container restarts/scale-down and are not shared across separate instances. The Vercel backend image does not include the local Python runtime, ML dependencies, or model artifacts, so actual sensor/vision model inference is unavailable in this deployment; use the local setup described in the main README for real model inference. Use this Vercel setup only for temporary presentation accounts and non-sensitive data, not production identity or safety-critical monitoring.

5. Deploy from `main`. If Vercel asks for a framework, let it read the services configuration; if necessary, select the Vercel Services/Container setup rather than configuring the project as only a static Vite site.

### 2. Verify

- Open `https://<your-project>.vercel.app/actuator/health`; it should return `{"status":"UP"}` after any cold start.
- Open the root site, create an account, sign in, and check that the dashboard lists seeded sites.
- Upload the sample sensor CSV and verify that it appears as `DEMO` data. It does not represent a connected sensor, and it may disappear after a container restart.
- For a short ESP32 presentation, use the Vercel site URL as the HTTPS API host and configure the same `SENSOR_INGEST_KEYS` secret in the device. Confirm real readings are labelled `LIVE`; uploaded readings are temporary and can reset.

Vercel's free compute quotas are finite and may change. Check the Vercel usage page before a presentation. If the backend scales down or the project reaches its free compute limit, requests and sensor uploads will be interrupted.

## Render alternative (also free for a limited demo)

Render can keep the frontend, backend, and database under one Render account, but the committed `render.yaml` currently specifies paid plans and would need to be changed before using it. Render's free web service spins down after 15 minutes without traffic, and its free PostgreSQL database expires after 30 days; local files on the free service are ephemeral. Choose this only for a short-lived demo where those limits are acceptable. See [Render free instance limitations](https://render.com/docs/free).

## Production and hardware safety

This repository is an academic presentation prototype, not a certified industrial safety system. The `vercel-demo` profile authenticates app users, but its account/data store is temporary and its free compute can scale down while idle. Do not send sensitive, safety-critical, or operational data. It is not appropriate for guaranteed always-on telemetry or alarms.

For production, separately configure the `production` profile with Keycloak, role-based authorization, durable PostgreSQL with backups, monitoring, restore procedures, and a continuously available backend. Validate sensors, units, thresholds, failure modes, and alerts before any operational use. The MQ-2 raw ADC value is not ppm; only send calibrated gas measurements as `gas`.
