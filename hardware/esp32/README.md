# ESP32 sensor sender

This Arduino sketch sends DHT22 temperature/humidity and the MQ-2's raw ADC signal to IndustrialGuard every 10 seconds. It uses the same site-scoped device endpoint as other gateways:

```http
POST https://<your-project>.vercel.app/api/v1/device/readings
X-Device-Key: <site-device-key>
Content-Type: application/json
```

Example payload:

```json
{"type":"mq2","value":1320,"siteId":"plant-a","zone":"Zone C — Chemical Storage"}
```

## Wiring

- DHT22: VCC to 3.3 V, GND to GND, DATA to ESP32 GPIO 4. Use a pull-up on DATA if your DHT22 module does not include one.
- MQ-2 module: power it as specified by its module, connect grounds, and send analog output through a voltage divider/level shifter to ESP32 GPIO 34. ESP32 ADC pins must never receive more than 3.3 V; many MQ-2 boards can output up to 5 V.
- Allow the MQ-2 to warm up as required by its manufacturer. Gas sensors require calibration and are not safety-certified by this demo.

## Configure and flash

1. Install the Arduino ESP32 board support and the **DHT sensor library by Adafruit** (plus **Adafruit Unified Sensor**).
2. Copy `secrets.example.h` to `secrets.h`; keep `secrets.h` private and do not commit it.
3. Set Wi-Fi name/password, the Vercel project API URL, `SITE_ID`, and `DEVICE_KEY` in `secrets.h`. The key must match the `siteId=secret` entry in the Vercel backend's `SENSOR_INGEST_KEYS`.
4. Put the trusted CA certificate for the API host into `IG_API_ROOT_CA` in `secrets.h`. TLS verification is enabled; the sketch refuses to send if this is blank.
5. Select the ESP32 board/port, flash, and open Serial Monitor at 115200 baud. HTTP status `201` means a reading was accepted.

The API assigns its own receive timestamp, so the ESP32 does not need a real-time clock. If Wi-Fi/API is unavailable, the sketch logs the failed send and tries again on the next sample; it does not queue old readings. In the Vercel-only demo configuration, in-memory readings are temporary and may be lost when the service restarts or scales down.

## Reading meaning

- `temperature` (`°C`) and `humidity` (`%`) feed the existing thresholds/risk workflow.
- `mq2` (`ADC counts`, 0–4095) is a raw electrical signal. It is persisted, graphed, and can report online status, but it does **not** mean ppm and does not change risk scoring.
- Do not map the MQ-2 ADC value directly to `gas` ppm. A calibrated gas conversion needs the exact module/load resistor, preheat procedure, target-gas curve, and calibration. Other supported normalized readings are `gas` in ppm and `smoke` in percent.

For local demonstrations, point the sketch at a public HTTPS API deployment. Do not expose a laptop's unauthenticated development API directly to the internet.
