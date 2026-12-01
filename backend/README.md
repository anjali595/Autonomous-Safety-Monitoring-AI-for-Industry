# IndustrialGuard AI Backend

This backend is a Spring Boot 3 application that provides the safety monitoring API for the existing IndustrialGuard AI frontend and its sensor/vision integration model artifacts.

## Overview

The project includes:

- REST endpoints for sensor ingestion and history
- Vision event ingestion for an external camera/PPE pipeline
- Rule-based risk fusion for SAFE / WARNING / CRITICAL states
- Persisted site registry with site-scoped monitoring and analytics
- Alert lifecycle management and incident tracking
- Dashboard and analytics summaries
- OpenAPI documentation via Springdoc
- SQLite persistence for prototype use
- Python adapters for the trained sensor classifier and YOLO PPE detector

## Integration status

- The frontend service layer calls this API; set `VITE_API_BASE_URL` when the backend is not at `http://localhost:8080/api/v1`.
- The trained sensor model is available at `POST /api/v1/ml/sensor-predictions`.
- YOLO image and video inference are available at `POST /api/v1/vision/predictions`. Each detection is stored as a vision event; `no-helmet` and `no-vest` detections create violation alerts and feed the risk calculation.
- WebSockets are not used; the frontend polls sensor/risk data.
- Production API access uses Keycloak OIDC bearer tokens and realm roles; device gateways use a separate site-scoped key at `POST /api/v1/device/readings`.
- Missing observations remain missing. The frontend shows unobserved sensors as offline and does not synthesize readings or risk scores.
- Demo Lab offers labeled scenario/manual readings, CSV/JSON imports, trained-model batch predictions, and image/video PPE inference. Live sensor ingestion remains unchanged.

## Setup

1. Ensure Java 17+ is installed.
2. Use a Python version supported by `backend/ml/requirements.txt` (Python 3.11 is recommended), then create and install the Python environment from the project root:

   ```powershell
   py -3.11 -m venv .venv-demo
   .\.venv-demo\Scripts\python.exe -m pip install torch torchvision --index-url https://download.pytorch.org/whl/cpu --extra-index-url https://pypi.org/simple
   .\.venv-demo\Scripts\python.exe -m pip install -r backend\ml\requirements.txt
   ```

3. From the `backend/` directory, start the app with both trained inference adapters enabled:

   ```powershell
   .\run-local.ps1
   ```

   The script checks the local model files and Python dependencies, then configures the interpreter and model paths. For API-only development without Python inference, use `mvn spring-boot:run` instead; model and image/video prediction controls will correctly remain unavailable in that mode.

4. The application listens on:

   http://localhost:8080

5. Swagger UI is available at:

   http://localhost:8080/swagger-ui.html

6. To run the existing frontend against the backend, open another terminal:

   ```powershell
   cd Frontend
   $env:VITE_API_BASE_URL = "http://localhost:8080/api/v1"
   npm run dev
   ```

   Sensor readings and vision events must be ingested before the dashboard can display measured values or a risk assessment.

## Configuration

The main settings are in `backend/src/main/resources/application.yml`.

Relevant environment variables:

- `SERVER_PORT` default `8080`
- `DATABASE_URL` default `jdbc:sqlite:./industrialguard.db` (created in the backend directory)
- `CORS_ALLOWED_ORIGINS` defaults to local Vite dev and preview origins; set this to the exact trusted frontend origins in deployment
- `ML_ENABLED` default `false`
- `ML_PYTHON` default `python`
- `ML_SCRIPT` default `./ml/predict.py`
- `ML_MODEL` default `../industrialguard_sensor_model.joblib`
- `ML_TIMEOUT_SECONDS` default `20`
- `ML_VISION_SCRIPT` default `./ml/predict_yolo.py`
- `ML_VISION_MODEL` default `../best.pt`
- `ML_VISION_TIMEOUT_SECONDS` default `120`
- `SENSOR_INGEST_KEYS` site-scoped gateway secrets in `siteId=secret;siteId=secret` format; store only as a deployment secret

The `production` Spring profile switches to PostgreSQL, Flyway-managed schema, Keycloak JWT validation, role checks, disabled demo-site seeding, and a public health probe. Deployment artifacts and required Keycloak/Vercel setup are documented in [the production deployment guide](../deployment/README.md).

Enable model inference with `ML_ENABLED=true`. The configured Python interpreter must have the packages in `backend/ml/requirements.txt` and CPU PyTorch installed. The model files remain in the project root. Use [`run-local.ps1`](./run-local.ps1) to set absolute local paths and enable both adapters without changing the deployment defaults.

## Main API endpoints

### Sensors

- `POST /api/v1/sensors/readings` - ingest a live sensor value
- `POST /api/v1/device/readings` - ingest a live gateway value using the `X-Device-Key` for the supplied site
- `POST /api/v1/sensors/readings/demo` - ingest up to 500 demo readings as JSON
- `POST /api/v1/sensors/readings/import?siteId=plant-a` - import demo readings from a CSV or JSON multipart upload (`file`) into the selected site
- `GET /api/v1/sensors/readings?siteId=plant-a` - query readings by site, type, and window
- `GET /api/v1/sensors/latest?siteId=plant-a` - current readings and connection status for the selected site
- `GET /api/v1/sensors/definitions?siteId=plant-a` - sensor thresholds matching the frontend contract

The live endpoint labels readings `LIVE`; a sensor is online only while its latest reading is live and no more than five minutes old. Demo endpoints label readings `DEMO` and do not mark hardware online. Both sources use the same site-specific persistence, alerts, dashboard, and risk workflow. Demo imports are limited to 2 MB and 500 readings, and the complete batch is validated before it is ingested. When a site is supplied to an import, rows that specify a different site ID are rejected rather than leaking data across sites.

For connected hardware, a gateway posts the documented JSON contract over HTTPS. Supported types are `temperature`, `humidity`, `gas`, `smoke`, and `mq2`; MQ-2 readings are stored as raw 12-bit ADC counts and are intentionally excluded from gas-risk scoring until calibrated. In production, `SENSOR_INGEST_KEYS` is configured as semicolon-separated `siteId=secret` pairs; the site must match the key. The ESP32 + DHT22 + MQ-2 example is in [`hardware/esp32`](../hardware/esp32/README.md). Native MQTT, Modbus, and serial drivers are not included.

### Sites

- `GET /api/v1/sites` - list the persisted sites (Plant A and Plant B are seeded for existing data)
- `POST /api/v1/sites` - create a site by name and optional location

```json
{ "name": "North Warehouse", "location": "Building 4" }
```

Site IDs are generated from the site name. Dashboard, analytics, risk, readings, alerts, incidents, vision events, and stored model predictions accept a `siteId` filter. Omitting it from legacy API calls preserves the existing all-sites behavior.

Sensor CSV files require `type` and `value` headers. The optional headers are `siteId`, `zone`, and `recordedAt`:

```csv
type,value,siteId,zone,recordedAt
temperature,38,plant-a,Zone A,2026-10-28T12:30:00Z
gas,82,plant-a,Zone C,2026-10-28T12:30:02Z
```

Sensor JSON files can be an array or an object containing a `readings` array:

```json
{
  "readings": [
    { "type": "temperature", "value": 38, "siteId": "plant-a", "zone": "Zone A" },
    { "type": "gas", "value": 82, "siteId": "plant-a", "zone": "Zone C" }
  ]
}
```

### Vision

- `POST /api/v1/vision/events` - ingest PPE/camera events
- `POST /api/v1/vision/predictions` - classify an uploaded image or video with `best.pt`, store detections as vision events, and return detection details
- `GET /api/v1/vision/events?siteId=plant-a` - recent vision events for one site

The CV request contract is:

```json
{
  "eventType": "ppe_detection",
  "className": "no-helmet",
  "confidence": 0.87,
  "violation": true,
  "cameraId": "CAM-03",
  "zone": "Zone A — Assembly Line",
  "siteId": "plant-a",
  "evidenceRef": "optional-evidence-reference"
}
```

Inference accepts multipart form data with either `image` (JPEG, PNG, WebP, or BMP) or `video` (MP4, MOV, AVI, MKV, or WebM), plus `cameraId`, `zone`, and `siteId`. Images are limited to 10 MB; videos are limited to 100 MB and 60 seconds. Videos are sampled every two seconds (up to 30 frames). For example:

```powershell
curl.exe -X POST http://localhost:8080/api/v1/vision/predictions `
  -F "image=@..\construction safety.v1i.yolov8\test\images\ppe_0000_jpg.rf.1311f46e13f86fc1e8afc2fec9993a71.jpg" `
  -F "cameraId=CAM-03" `
  -F "zone=Zone A - Assembly Line" `
  -F "siteId=plant-a"
```

The response contains the class, confidence, bounding box, violation flag, and persisted event ID for each detection. The uploaded file is temporary and removed after inference; only detections and linked alerts are persisted.

### Risk

- `GET /api/v1/risk/current?siteId=plant-a` - current site risk assessment
- `GET /api/v1/risk/history?since=2026-10-01T00:00:00Z&siteId=plant-a` - site-specific risk history

### Alerts

- `GET /api/v1/alerts` - list alerts with filters
- `PATCH /api/v1/alerts/{id}/acknowledge` - acknowledge an alert
- `PATCH /api/v1/alerts/{id}/resolve` - resolve an alert

### Incidents

- `POST /api/v1/incidents` - create an incident
- `GET /api/v1/incidents` - list incidents
- `GET /api/v1/incidents/{id}` - fetch an incident
- `PATCH /api/v1/incidents/{id}/status` - change status
- `PATCH /api/v1/incidents/{id}/assign` - assign an incident
- `POST /api/v1/incidents/{id}/notes` - add note
- `PATCH /api/v1/incidents/{id}/escalate` - escalate severity

### Dashboard and analytics

- `GET /api/v1/dashboard?siteId=plant-a` - site-specific dashboard metrics
- `GET /api/v1/analytics?siteId=plant-a` - site-specific analytics summaries

### ML integration

- `GET /api/v1/ml/status` - check adapter readiness
- `POST /api/v1/ml/sensor-predictions` - run a joblib model prediction on supplied feature keys
- `POST /api/v1/ml/sensor-predictions/import?siteId=plant-a` - run batch predictions from a CSV or JSON multipart upload (`file`), limited to 2 MB and 100 rows; prediction results and model inputs are persisted under the selected site and positive fire-alarm predictions feed that site's risk assessment
- `GET /api/v1/ml/sensor-predictions/history?siteId=plant-a` - retrieve stored prediction inputs and results for a site

Feature CSV files use one header per model feature and one sample per row. Feature JSON files can be an array of feature objects, an object containing a `records` array, or records wrapped in a `features` object:

```json
{
  "records": [
    {
      "features": {
        "Temperature[C]": 25,
        "Humidity[%]": 50,
        "TVOC[ppb]": 200,
        "eCO2[ppm]": 400,
        "Raw H2": 13000,
        "Raw Ethanol": 19000,
        "Pressure[hPa]": 939,
        "PM1.0": 1.2,
        "PM2.5": 2.4,
        "NC0.5": 8.2,
        "NC1.0": 1.5,
        "NC2.5": 0.3
      }
    }
  ]
}
```

The sensor model currently requires these feature keys: `Temperature[C]`, `Humidity[%]`, `TVOC[ppb]`, `eCO2[ppm]`, `Raw H2`, `Raw Ethanol`, `Pressure[hPa]`, `PM1.0`, `PM2.5`, `NC0.5`, `NC1.0`, and `NC2.5`. These are the trained model's features; the four live dashboard sensor types do not by themselves provide all of them.

## Example payloads

### Sensor reading

```json
{
  "type": "gas",
  "value": 86,
  "siteId": "plant-a",
  "zone": "Zone C — Chemical Storage",
  "recordedAt": "2026-10-28T12:30:00Z"
}
```

### Vision event

```json
{
  "eventType": "ppe_detection",
  "className": "no-helmet",
  "confidence": 0.87,
  "violation": true,
  "cameraId": "CAM-03",
  "zone": "Zone A — Assembly Line",
  "siteId": "plant-a",
  "evidenceRef": "evidence/cam03/2026-10-28.jpg",
  "occurredAt": "2026-10-28T12:35:00Z"
}
```

### Incident creation

```json
{
  "type": "PPE Violation",
  "severity": "warning",
  "siteId": "plant-a",
  "zone": "Zone A — Assembly Line",
  "description": "Worker without helmet detected at assembly station.",
  "assignedTo": "Anjali Kumari"
}
```

## Risk fusion rules

The backend applies a conservative rule-based fusion model:

- Temperature: warning at >=35°C, critical at >=45°C
- Humidity: warning at >=60%, critical at >=75%
- Gas: warning at >=50 ppm, critical at >=80 ppm
- Smoke: warning at >=15%, critical at >=30%
- Vision violations add warning/critical risk depending on detection confidence
- The overall state becomes:
  - SAFE when no warning or critical signals are active
  - WARNING when warning signals are present
  - CRITICAL when any critical signal or high-confidence PPE violation exists

## Validation

The backend tests cover sensor persistence and validation, and exercise sensor/CV ingestion through the REST API:

```bash
mvn -f backend/pom.xml test
```

The sensor-model adapter should be enabled only with the actual feature measurements expected by the trained artifact. The API does not infer unavailable feature values from the dashboard's smaller sensor set.

## Notes

The sensor artifact is a trained scikit-learn fire-alarm classifier. Its output and confidence are the model's estimates, not a guarantee of perfect prediction. The Demo Lab only enables model inference when the configured adapter and dependencies are available. The YOLO weights detect the five classes defined in `construction safety.v1i.yolov8/data.yaml`: `helmet`, `no-helmet`, `no-vest`, `person`, and `vest`. The backend stores every detected class; only `no-helmet` and `no-vest` are treated as PPE violations. Simulated PPE events are explicitly labeled and are not model predictions.
