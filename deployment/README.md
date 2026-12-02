# Free presentation deployment

## Recommended: one Vercel project

The root `vercel.json` configures Vercel's **Services** and **Container Runtime** (both currently Beta and available on all plans) to deploy the Vite frontend and existing Spring Boot Docker backend together. The site and API share one Vercel project and domain: `/` serves the website, `/api/*` reaches Spring Boot, and `/actuator/*` reaches its health endpoint.

Vercel does not provide a durable relational database itself. For persistent readings, install a free PostgreSQL integration such as Neon from **Vercel Dashboard → Storage / Marketplace**. It is managed from the Vercel project, though the database is technically provided by Neon. Without a database integration, Vercel's temporary container filesystem is not durable and must not be used for sensor history.

This is a $0 demo setup only while all provider free-tier limits are respected. Vercel Hobby currently includes monthly function allowances; exceeding them can pause deployments. The Spring service scales down when idle. Expect cold starts and do not treat this configuration as a continuously available or safety-critical sensor system.

### 1. Prepare the database

1. Create a free PostgreSQL database using the Vercel Marketplace integration (Neon is supported).
2. Select the free plan and connect the resource to the Vercel project after creating that project.
3. Keep the database connection values private. Do not commit them or place them in any `VITE_*` variable.

### 2. Create the Vercel project

1. Import `anjali595/Autonomous-Safety-Monitoring-AI-for-Industry` from GitHub and select the `main` branch.
2. Set **Root Directory** to `.` (the repository root), not `Frontend` or `backend`.
3. Use the root `vercel.json` configuration. It defines a Vite frontend service and a Spring Boot container service. Do not override it with a single static-site build/output configuration.
4. Before deploying, add these environment variables in **Project Settings → Environment Variables**:

| Variable | Value | Exposure |
|---|---|---|
| `VITE_API_BASE_URL` | `/api/v1` | Public frontend build setting |
| `VITE_AUTH_MODE` | `demo` | Public frontend build setting |
| `SPRING_PROFILES_ACTIVE` | `presentation` | Backend runtime |
| `PORT` | `8080` | Backend runtime |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<host>/<database>?sslmode=require` | Backend secret/config |
| `SPRING_DATASOURCE_USERNAME` | Database username | Backend secret |
| `SPRING_DATASOURCE_PASSWORD` | Database password | Backend secret |
| `CORS_ALLOWED_ORIGINS` | `https://<your-project>.vercel.app` | Backend config |
| `ML_ENABLED` | `false` | Backend config |
| `SENSOR_INGEST_KEYS` | `plant-a=<long-random-secret>` | Backend secret; needed for hardware |

Use the host, database name, username, and password from the database provider's connection dialog. Set `CORS_ALLOWED_ORIGINS` to the exact Vercel production origin, with no path or trailing slash. `VITE_API_BASE_URL` is intentionally a relative URL so the browser calls the API through the same Vercel domain.

The `presentation` profile seeds demo sites on an empty database. Its API is publicly writable and demo sign-in does not verify identities; use sample/demo data only. Do not enable this profile for real users or safety-critical monitoring.

4. Deploy from `main`. If Vercel asks for a framework, let it read the services configuration; if necessary, select the Vercel Services/Container setup rather than configuring the project as only a static Vite site.

### 3. Verify

- Open `https://<your-project>.vercel.app/actuator/health`; it should return `{"status":"UP"}` after any cold start.
- Open the root site, use the demo sign-in, and check that the dashboard lists seeded sites.
- Upload the sample sensor CSV and verify that it appears as `DEMO` data. It does not represent a connected sensor.
- For an ESP32, use the Vercel site URL as the HTTPS API host and configure the same `SENSOR_INGEST_KEYS` secret in the device. Confirm real readings are labelled `LIVE`.

Vercel's free compute quotas and the database's free storage/compute quotas are finite and may change. Check each provider's usage page before a presentation. If the Vercel backend pauses or sleeps, requests and live sensor uploads will be interrupted until it resumes.

## Render alternative (also free for a limited demo)

Render can keep the frontend, backend, and database under one Render account, but the committed `render.yaml` currently specifies paid plans and would need to be changed before using it. Render's free web service spins down after 15 minutes without traffic, and its free PostgreSQL database expires after 30 days; local files on the free service are ephemeral. Choose this only for a short-lived demo where those limits are acceptable. See [Render free instance limitations](https://render.com/docs/free).

## Production and hardware safety

This repository is an academic presentation prototype, not a certified industrial safety system. The demo profile has no user authentication or authorization for API writes. Do not send sensitive, safety-critical, or operational data. Vercel's free serverless/container compute can scale down while idle, so it is not appropriate for guaranteed always-on telemetry or alarms.

For production, separately configure the `production` profile with Keycloak, role-based authorization, durable PostgreSQL with backups, monitoring, restore procedures, and a continuously available backend. Validate sensors, units, thresholds, failure modes, and alerts before any operational use. The MQ-2 raw ADC value is not ppm; only send calibrated gas measurements as `gas`.
