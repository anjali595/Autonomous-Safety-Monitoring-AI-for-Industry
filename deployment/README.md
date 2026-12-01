# Presentation deployment (Vercel + Render)

Vercel hosts the React/Vite frontend. The Spring Boot API cannot run as a Vercel static site, so the presentation setup runs the API on Render and stores data in a managed PostgreSQL database. The Render blueprint at the project root provisions one API and one database; Flyway creates/validates the schema on startup.

This Render blueprint is a public presentation/demo backend, not a safety-critical deployment. The API write routes are open in the `presentation` profile; use sample data only. The frontend can still use Keycloak for user sign-in, but the presentation API does not validate those user tokens. The existing `production` profile remains available with PostgreSQL, Flyway, Keycloak JWT validation, and role-based API access.

## 1. Make the backend available to Render

Render needs the repository root containing `render.yaml`, `backend/`, and `deployment/`. These files are included in this repository; select the repository root when creating the Render Blueprint. If you deploy from a separate repository, copy the same backend and deployment files there. Do not put database passwords or device keys in Git.

In Render, create a Blueprint from that repository and use the root `render.yaml`. It creates:

- `industrialguard-api` — Dockerized Spring Boot API using the `presentation` profile.
- `industrialguard-db` — managed PostgreSQL database; the backend derives its JDBC URL from Render's linked database environment.

Set these Blueprint values when prompted:

- `CORS_ALLOWED_ORIGINS`: the exact Vercel origin, e.g. `https://<your-project>.vercel.app`. Add `http://localhost:5173` only if you also need local frontend testing. Do not include a path or trailing slash.
- `SENSOR_INGEST_KEYS`: a site-scoped secret such as `plant-a=<long-random-secret>`. Keep it in Render secret settings and the device only.

The demo data seeder creates example sites on an empty database. The SQLite file in the local workspace is not uploaded or copied; hosted data is stored in PostgreSQL and survives API redeploys. The existing data is not automatically migrated from SQLite. Keep Render's database plan/backups enabled and test a restore before relying on any records.

Wait for the API deployment to finish, then check `https://<render-api-host>/actuator/health` returns `{"status":"UP"}`.

## 2. Deploy the frontend to Vercel

Import the complete project repository into Vercel. Either deployment layout is supported:

- **Recommended:** set Root Directory to `Frontend`; use `npm run build` and output directory `dist`.
- **Repository root:** leave Root Directory as `.`; the root [`vercel.json`](../vercel.json) installs/builds the frontend in `Frontend/`, publishes `Frontend/dist`, and rewrites SPA routes to `index.html`.

Do not set the Root Directory to `backend/`. A deployment can show **Ready** while still returning `404 NOT_FOUND` if it publishes no frontend `index.html`.

For the presentation flow, configure these Vercel project environment variables for **Production**:

```text
VITE_API_BASE_URL=https://<render-api-host>/api/v1
VITE_AUTH_MODE=demo
```

Replace the example host with the actual public Render service URL; do not leave the placeholder or use `localhost`. A Vercel browser app cannot reach the Spring API running on a developer's computer. These `VITE_*` values are public build-time configuration, so add them as **Config**, then redeploy the frontend.

This restores the prior sign-in/sign-up presentation and works without an identity provider. Demo sign-in is simulated; signup validates the presentation form but does not create or persist an account. The demo signup code (`FUTURE2026`) is public in the frontend and is not an access-control measure. The Render `presentation` API is also publicly writable, so use sample data only.

For real account sign-in and registration instead, set the following Vercel variables and do not set `VITE_AUTH_MODE=demo`:

```text
VITE_API_BASE_URL=https://<render-api-host>/api/v1
VITE_AUTH_MODE=oidc
VITE_KEYCLOAK_URL=https://<keycloak-host>
VITE_KEYCLOAK_REALM=industrialguard
VITE_KEYCLOAK_CLIENT_ID=industrialguard-web
```

The Keycloak URL, realm, and client must exist before sign-in or registration can work. Configure the Keycloak client as a **public browser client** using standard authorization code flow with PKCE (S256). Add the exact Vercel deployment URL as a valid redirect URI and web origin. Enable self-registration in the realm if users should be able to use the signup page. The signup link and action launch Keycloak's registration flow; Vercel itself does not provide user accounts.

Deploy, then set `CORS_ALLOWED_ORIGINS` in Render to the exact Vercel origin assigned to the project and redeploy/restart the API. No backend, database, or device secret belongs in Vercel. `VITE_*` variables are public build-time values; only public service URLs, realm, and client ID belong there. The committed [`Frontend/.env.example`](../Frontend/.env.example) lists the frontend variables; replace the example hosts with the deployed service URLs.

### Troubleshoot Vercel `404: NOT_FOUND`

1. In Vercel **Project Settings → Git**, confirm the connected repository and production branch are the ones containing this project. The deployment's commit should match the latest commit on that branch, not an older `Initial commit`.
2. In **Project Settings → Build and Development Settings**, confirm Root Directory is `Frontend` or `.`. The root `vercel.json` supports `.`, while `Frontend/vercel.json` supports `Frontend`.
3. Check the build log for a successful Vite build and verify that the published output contains `index.html` from `Frontend/dist`.
4. Redeploy the latest commit to Production and confirm the production domain is assigned to that deployment.

## 3. Connect an ESP32

The example at [`hardware/esp32/industrialguard_esp32.ino`](../hardware/esp32/industrialguard_esp32.ino) samples a DHT22 (temperature and humidity) and MQ-2 (raw ADC signal) and sends each to the API. It requires the device key for the target site.

For the seeded `plant-a` site, configure the same secret in Render and in the firmware:

```text
SENSOR_INGEST_KEYS=plant-a=<long-random-secret>
```

The device sends `POST /api/v1/device/readings` with `X-Device-Key` and JSON fields `type`, `value`, `siteId`, and `zone`. Successful readings are stored as `LIVE`; a sensor is online while its newest reading is less than five minutes old.

**MQ-2 accuracy:** raw ADC counts are not ppm. The new `mq2` channel displays the electrical reading and is excluded from risk scoring. Only send a `gas` reading in ppm after calibrating the exact sensor/module for a target gas. Do not connect a 5 V MQ-2 analog output directly to an ESP32 ADC pin; use a suitable voltage divider/level shifter and common ground.

## Presentation checks

1. Open the Vercel URL, sign in using the demo option, and select a site.
2. Use Demo Lab to upload sample data or run a scenario. Demo-imported sensors remain offline.
3. Power the configured ESP32. Verify temperature, humidity, and MQ-2 show as live on the selected site; unplugging it should make them offline after five minutes.
4. Confirm the Render API health endpoint is `UP` and confirm database records remain after an API redeploy.

The platform accepts other supported normalized types (`gas` in calibrated ppm and `smoke` as a percent) through the same endpoint. MQTT/Modbus/serial integrations still need an edge adapter that converts their protocol and units to this HTTPS contract.
