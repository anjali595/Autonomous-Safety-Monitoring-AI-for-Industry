# Free presentation deployment

## Recommended: one Vercel project

The root `vercel.json` configures Vercel's **Services** and **Container Runtime** (both currently Beta and available on all plans) to deploy the Vite frontend and existing Spring Boot Docker backend together. The site and API share one Vercel project and domain: `/` serves the website, `/api/*` reaches Spring Boot, and `/actuator/*` reaches its health endpoint.

The backend uses a Supabase PostgreSQL database connected through the Vercel Marketplace integration. This is required because Vercel containers can stop or scale independently; an in-memory database would lose accounts and readings or give different instances inconsistent data. Supabase and Vercel free tiers have usage limits that can change, so check both providers' current quotas.

This can stay within Vercel Hobby's free compute limits for light presentation use; quotas can change and exceeding them can pause deployments. The Spring service scales down when idle. Expect cold starts and do not treat this configuration as a continuously available or safety-critical sensor system. Model files are served as static frontend assets; inference runs on each visitor's device, not on Vercel's CPU.

### 1. Create the Vercel project

1. Import `anjali595/Autonomous-Safety-Monitoring-AI-for-Industry` from GitHub and select the `main` branch.
2. Set **Root Directory** to `.` (the repository root), not `Frontend` or `backend`.
3. Use the root `vercel.json` configuration. It defines a Vite frontend service and a Spring Boot container service. Do not override it with a single static-site build/output configuration.
4. Before deploying, install the **Supabase integration** from the Vercel Marketplace and connect it to this Vercel project. Keep the generated `POSTGRES_URL`, `POSTGRES_HOST`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, and `POSTGRES_DATABASE` variables enabled for the deployment environments you use. `POSTGRES_URL` must be copied from Supabase's **Transaction pooler** connection dialog (typically port `6543`), not `POSTGRES_URL_NON_POOLING`. For the shared pooler, preserve its URL username (`postgres.<PROJECT_REF>`); the backend uses the username in `POSTGRES_URL` when present and falls back to `POSTGRES_USER` only when the URL has no username. It uses `POSTGRES_PASSWORD` for the password and disables server-side prepared statements for transaction-pooler compatibility.
5. Add these application environment variables in **Project Settings → Environment Variables**:

| Variable | Value | Exposure |
|---|---|---|
| `VITE_AUTH_MODE` | `password` | Public frontend build setting |
| `SPRING_PROFILES_ACTIVE` | `vercel-demo` | Backend runtime |
| `PORT` | `8080` | Backend runtime |
| `AUTH_JWT_SECRET` | At least 32 random bytes (for example, a 64-character random value) | Backend secret; never expose to the frontend |
| `AUTH_STAFF_CODE` | `FUTURE2026` (the backend default) | Backend runtime; signup validates this server-side |
| `SENSOR_INGEST_KEYS` | `plant-a=<long-random-secret>` | Backend secret; needed for hardware |
| `RESEND_API_KEY` | API key from your Resend account | Backend secret; required to send alert emails |
| `ALERT_EMAIL_FROM` | A sender address authorized by Resend | Backend runtime; required to send alert emails |

The frontend defaults to the same-origin `/api/v1` route, which Vercel sends to the backend. The `vercel-demo` profile allows the current `https://industrialguardai-mini.vercel.app` origin by default. If you use another Vercel domain or a custom domain, add `CORS_ALLOWED_ORIGINS` with the exact origin, including `https://` and no trailing slash. Generate a unique signing key, keep it stable across redeployments and backend instances, and store it only as a Vercel backend environment variable. Do not paste database credentials into frontend (`VITE_`) variables.

The backend fails at startup if the `vercel-demo` profile has no PostgreSQL connection, rather than silently reverting to disposable in-memory storage. It opens the HTTP listener before running Flyway so Vercel can detect the container; incoming requests wait briefly for migrations to finish. On first connection, Flyway creates the tables and seeds the two initial sites. Password accounts, sensor readings, alerts, incidents, risks, and model predictions are stored in the shared database, so signing out and back in or reaching another Vercel instance does not discard them. Existing accounts or readings from an earlier in-memory deployment cannot be recovered; create accounts again after connecting Supabase.

The V4 migration also seeds a primary safety officer (`abloq1112024@gmail.com`) and emergency contacts 112, 101, and 108. Officer escalation rules, emergency contacts, and the email-notification toggle are saved in Supabase through **Settings**. Alert emails are sent after the alert transaction commits and include the alert severity, site, zone, source, timestamp, recommendation, and event context. Configure both email variables above; Resend may require a verified sender domain, and its test sender can only deliver to an authorized recipient. Email cannot be delivered until the Resend account and sender are configured. The signup form requires the staff code, and the backend rejects invalid codes. If using Keycloak instead of password auth, enforce the staff code in the identity provider before enabling provider-based registration.

The Dashboard polls unresolved alerts and current critical risk and plays a generated siren tone. Browsers require a user gesture before audio playback; if autoplay is blocked, use **Enable siren sound** on the Dashboard once. **Stop siren** silences only the currently active alert signals in this browser; a new alert re-arms it. Emergency Contacts are quick-dial links only, not a dispatch or certified safety service. Confirm the local routing for 112, 101, and 108 and facility-specific contact numbers with local authorities.

The trained sensor classifier and YOLO PPE model are exported as browser-compatible static files in `Frontend/public/models/`. The Data & Testing Lab detects these files and runs model inference in the visitor's browser using WebAssembly; sensor CSV/JSON inputs and camera images/videos are processed locally and are not uploaded for inference. Actual YOLO detections are sent to the backend as vision events so the existing alerts and risk workflow can use them. This avoids installing Python, PyTorch, or YOLO in the Vercel container and avoids using Vercel CPU for model inference. Visitors still need a modern browser with WebAssembly; initial PPE use downloads the ONNX model and browser runtime.

When retraining/replacing a model, update the source weights under `ML Model/` and regenerate the browser assets with `python tools/export_browser_models.py` in the local model environment, then deploy the updated `Frontend/public/models/` files. Do not use this academic prototype for production identity or safety-critical monitoring.

6. Deploy from `main`. If Vercel asks for a framework, let it read the services configuration; if necessary, select the Vercel Services/Container setup rather than configuring the project as only a static Vite site.

### 2. Verify

- Open `https://<your-project>.vercel.app/actuator/health`; it should return `{"status":"UP"}` after any cold start.
- Open the root site, create an account, sign out, sign in again, and check that the dashboard lists both seeded sites.
- During account creation, enter the staff code `FUTURE2026`; an incorrect code must be rejected.
- In **Settings**, verify the primary alert email, add an officer/contact, save, then reload and confirm they persist. Configure `RESEND_API_KEY` and `ALERT_EMAIL_FROM` before expecting email delivery.
- Open **Emergency Contacts** and verify the site-specific phone links. On the Dashboard, confirm unresolved alerts sound the siren, stop it there, and verify a new alert re-arms it.
- Open **Data & Testing Lab**. Both trained model status cards should report ready. Try a model-feature CSV; for PPE, use a supported image or video. Confirm detections and generated vision events appear. The first PPE run downloads the model for browser inference.
- Upload the sample sensor CSV or submit a reading, then check Dashboard, Sensors, Alerts, Incidents, and Analytics. The pages refresh from the shared database while open; browser model predictions are also stored in the selected site's history.
- Refresh the page or wait for a backend cold start and confirm the account and stored records remain available.
- For a short ESP32 presentation, use the Vercel site URL as the HTTPS API host and configure the same `SENSOR_INGEST_KEYS` secret in the device. Confirm real readings are labelled `LIVE`; uploaded sample readings are labelled `DEMO`.

Vercel's free compute quotas are finite and may change. Check the Vercel usage page before a presentation. If the backend scales down or the project reaches its free compute limit, requests and sensor uploads will be interrupted.

## Render alternative (also free for a limited demo)

Render can keep the frontend, backend, and database under one Render account, but the committed `render.yaml` currently specifies paid plans and would need to be changed before using it. Render's free web service spins down after 15 minutes without traffic, and its free PostgreSQL database expires after 30 days; local files on the free service are ephemeral. Choose this only for a short-lived demo where those limits are acceptable. See [Render free instance limitations](https://render.com/docs/free).

## Production and hardware safety

This repository is an academic presentation prototype, not a certified industrial safety system. The `vercel-demo` profile uses durable PostgreSQL for account/data storage, but its free compute can scale down while idle and Supabase retention/backup depends on the selected plan. Do not send sensitive, safety-critical, or operational data. It is not appropriate for guaranteed always-on telemetry or alarms.

For production, separately configure the `production` profile with Keycloak, role-based authorization, durable PostgreSQL with backups, monitoring, restore procedures, and a continuously available backend. Validate sensors, units, thresholds, failure modes, and alerts before any operational use. The MQ-2 raw ADC value is not ppm; only send calibrated gas measurements as `gas`.
