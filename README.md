# IndustrialGuard AI

IndustrialGuard AI is an industrial safety monitoring prototype. It brings site-scoped sensor readings, PPE computer-vision events, risk assessments, alerts, incidents, and safety analytics into one web dashboard. Live hardware ingestion is supported alongside clearly labeled sample inputs.

> **Safety notice:** This is an academic/demo prototype, not a certified safety system. Do not rely on it as the sole means of detecting hazards or protecting people. Model predictions are estimates, not guarantees, and the platform does not control machinery or emergency stops.

## What it does

- **Site-scoped dashboard:** create/select sites and view only that site's readings, risk, alerts, incidents, and analytics.
- **Sensors:** accept temperature, humidity, calibrated gas, smoke, and raw MQ-2 ADC readings. Real devices show online only after recent `LIVE` readings; imported or manual `DEMO` data never marks hardware online.
- **Data Lab:** submit test sensor values, import sensor history from CSV/JSON, run the trained sensor model with feature CSV/JSON, and run PPE inference on image/video uploads when the Python models are available.
- **Safety workflow:** review risk assessments and alerts, track incidents through resolution, and explore site-specific trends.
- **ESP32 integration:** an Arduino example sends DHT22 temperature/humidity and MQ-2 raw ADC readings over HTTPS using a site-scoped device key.
- **Local persistence and deployment:** SQLite is used for local development; the Vercel-only demo profile uses an in-memory database that resets with its container. Render's optional PostgreSQL deployment is separate.

## Technology

| Area | Stack |
| --- | --- |
| Frontend | React, Vite, Tailwind CSS, Recharts |
| API | Java 17+, Spring Boot, REST |
| Local database | SQLite |
| Vercel-only demo database | In-memory H2 (temporary per container) |
| Optional Render deployment database | PostgreSQL with Flyway |
| ML / computer vision | Python, scikit-learn/joblib, Ultralytics YOLO, OpenCV |
| Hardware example | ESP32 Arduino, DHT22, MQ-2 |

## Run locally (Windows / PowerShell)

Prerequisites: Java 17+, Maven, Node.js (supported by the Vite version in `Frontend/package.json`), and Python 3.11 for local ML/vision inference.

### 1. Prepare Python inference (optional)

The backend API can run without Python inference. To enable the trained sensor and vision models, install their dependencies and keep the model artifacts at the project root:

```powershell
py -3.11 -m venv .venv-demo
.\.venv-demo\Scripts\python.exe -m pip install torch torchvision --index-url https://download.pytorch.org/whl/cpu --extra-index-url https://pypi.org/simple
.\.venv-demo\Scripts\python.exe -m pip install -r backend\ml\requirements.txt
```

Local model inference also requires `industrialguard_sensor_model.joblib` and `best.pt` at the project root. These artifacts are not required for the basic dashboard/API flow.

### 2. Start the API

From the project root:

```powershell
Set-Location backend
.\run-local.ps1
```

The script checks the model files and Python packages, enables both inference adapters, and starts Spring Boot at `http://localhost:8080`. Password-based sign-up and sign-in are enabled in local profiles. If `AUTH_JWT_SECRET` is not set locally, the backend generates a temporary signing key on startup; existing accounts remain in SQLite, but users must sign in again after a backend restart. For API-only development without Python models, run `mvn spring-boot:run` from `backend\`; inference status will remain unavailable in that mode. The Vercel container does not include Python, the model artifacts, or their dependencies, so real sensor/vision inference is available only in a locally prepared backend unless those runtime assets are separately supplied.

The local SQLite database is created under `backend\`. Do not replace it with a real device feed unless the hardware is connected and configured.

### 3. Start the frontend

In another terminal, from the project root:

```powershell
Set-Location Frontend
npm ci
$env:VITE_API_BASE_URL = "http://localhost:8080/api/v1"
npm run dev
```

Open `http://localhost:5173`. The frontend environment variable can also be set in an untracked `Frontend\.env.local`. The local Vite development mode enables the email/password forms automatically.

### 4. Validate

```powershell
# From backend\
mvn test

# From Frontend\
npm run build
```

The API health check is `http://localhost:8080/actuator/health`; Swagger UI is `http://localhost:8080/swagger-ui.html`.

## Sample CSV files

The files in [`samples/`](./samples/) can be uploaded from **Data Lab** after selecting a site:

- [`sensor-history-sample.csv`](./samples/sensor-history-sample.csv) — multiple time-stamped readings for temperature, humidity, gas, smoke, and MQ-2. The importer assigns it to the currently selected site. Imported rows are `DEMO` data and leave sensors offline. Adjust the illustrative timestamps if needed.
- [`trained-model-test-sample.csv`](./samples/trained-model-test-sample.csv) — the trained model's 12 numeric features for batch prediction. Its exact feature names must be preserved. Predictions depend on the trained artifact and are not expected labels or guarantees.
- [`fire-alarm-model-input-sample.csv`](./samples/fire-alarm-model-input-sample.csv) — 20 compact sensor-feature rows using the trained model's exact 12 headers. Upload it in **Run the trained sensor model**; the file contains no labels or expected results, and predictions come from the loaded model.

Sensor-history CSV format:

```csv
type,value,zone,recordedAt
temperature,27.0,Assembly Line,2026-12-01T04:30:00Z
```

`type` and `value` are required; `siteId`, `zone`, and ISO-8601 `recordedAt` are optional. If `siteId` is omitted, the selected site is used. CSV/JSON imports are validated as a batch before storage. Imported data flows into that site's dashboard, history, alerts, and analytics. In the Vercel-only configuration, stored data is temporary and can reset when the service restarts or scales down.

The model CSV must include these columns:

```text
Temperature[C],Humidity[%],TVOC[ppb],eCO2[ppm],Raw H2,Raw Ethanol,Pressure[hPa],PM1.0,PM2.5,NC0.5,NC1.0,NC2.5
```

## ESP32 live readings

The example firmware and wiring notes are in [`hardware/esp32/`](./hardware/esp32/README.md). Configure Wi-Fi, the API URL, trusted TLS CA, site ID, and the matching `SENSOR_INGEST_KEYS` secret in a local `secrets.h` copied from `secrets.example.h`. Never commit device credentials.

- DHT22 sends temperature and humidity.
- MQ-2 sends raw ADC counts (`mq2`), **not ppm**. Use a suitable voltage divider/level shifter; do not connect a 5 V analog output directly to an ESP32 ADC input.
- Only calibrated gas sensors should send `gas` values in ppm.
- Sensors are online only while their most recent reading is `LIVE` and within the backend's freshness window. Demo imports do not simulate connected hardware.

The device endpoint is `POST /api/v1/device/readings` with `X-Device-Key`. MQTT, Modbus, and serial transports require a separate gateway/adapter.

## Deployment

The presentation deployment is documented in [`deployment/README.md`](./deployment/README.md):

- **Vercel (single-project temporary demo):** deploy from the repository root with the root `vercel.json`. It routes the frontend and Spring Boot container through one Vercel project and uses in-memory H2. Data can reset when the service scales down or restarts.
- **Render (alternative):** the root `render.yaml` is a separate Render deployment and currently requests paid plans. Render free services have cold starts, and its free PostgreSQL database expires after 30 days.
- Configure `VITE_AUTH_MODE=password`, a private `AUTH_JWT_SECRET`, and a private site-scoped device key where needed. The Vercel-only account and application data are held in in-memory H2 and can be lost when an instance restarts or requests reach another instance. A durable database and shared account store require an external database provider.

The Vercel-only password flow creates real accounts with BCrypt-hashed passwords and signed access tokens, but the account store is ephemeral and not shared across instances. Do not use it for production identities or safety-critical operations. The Render `presentation` profile remains a public showcase mode. The `production` API profile supports Keycloak/OIDC and role checks, but real identity-provider configuration, deployment operations, backup/restore, and security review must be completed before production use.

## Main API routes

- `POST /api/v1/sensors/readings` — live sensor reading
- `POST /api/v1/device/readings` — site-keyed device reading
- `POST /api/v1/sensors/readings/demo` — manual/demo batch
- `POST /api/v1/sensors/readings/import?siteId=...` — CSV/JSON demo history
- `POST /api/v1/ml/sensor-predictions/import?siteId=...` — trained-model CSV/JSON batch
- `POST /api/v1/vision/predictions` — image/video PPE inference (when enabled)

See [`backend/README.md`](./backend/README.md) for API details and configuration.

## Project

B.Tech CSE mini-project, Team 125, GLA University, Mathura.

- **Anjali Kumari** — Full-Stack Developer & AI/ML Lead
- **Abhay Singh** — Frontend Developer & UX Designer
