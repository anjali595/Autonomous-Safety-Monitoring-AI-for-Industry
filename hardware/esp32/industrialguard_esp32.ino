#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <HTTPClient.h>
#include <DHT.h>
#include <string.h>
#include "secrets.h"

static const char API_ROOT_CA[] PROGMEM = IG_API_ROOT_CA;

constexpr uint8_t DHT_PIN = 4;
constexpr uint8_t MQ2_ANALOG_PIN = 34;
constexpr uint32_t SAMPLE_INTERVAL_MS = 10000;

#define DHT_TYPE DHT22
DHT dht(DHT_PIN, DHT_TYPE);
WiFiClientSecure secureClient;

bool postReading(const char* type, float value, uint8_t decimals) {
  if (WiFi.status() != WL_CONNECTED) {
    Serial.println("Wi-Fi disconnected; reconnecting.");
    WiFi.reconnect();
    return false;
  }

  if (strlen(API_ROOT_CA) == 0) {
    Serial.println("Set API_ROOT_CA before sending HTTPS readings.");
    return false;
  }

  HTTPClient http;
  secureClient.setCACert(API_ROOT_CA);
  if (!http.begin(secureClient, IG_API_URL)) {
    Serial.println("Could not initialize the HTTPS request.");
    return false;
  }

  http.addHeader("Content-Type", "application/json");
  http.addHeader("X-Device-Key", IG_DEVICE_KEY);
  String body = "{\"type\":\"";
  body += type;
  body += "\",\"value\":";
  body += String(value, decimals);
  body += ",\"siteId\":\"";
  body += IG_SITE_ID;
  body += "\",\"zone\":\"";
  body += IG_ZONE;
  body += "\"}";

  const int status = http.POST(body);
  if (status > 0) {
    Serial.printf("%s reading accepted with HTTP %d\n", type, status);
  } else {
    Serial.printf("%s request failed: %s\n", type, http.errorToString(status).c_str());
  }
  http.end();
  return status == HTTP_CODE_CREATED;
}

void connectWiFi() {
  WiFi.mode(WIFI_STA);
  WiFi.begin(IG_WIFI_SSID, IG_WIFI_PASSWORD);
  Serial.print("Connecting to Wi-Fi");
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }
  Serial.println();
  Serial.print("Connected with IP ");
  Serial.println(WiFi.localIP());
}

void setup() {
  Serial.begin(115200);
  analogReadResolution(12);
  dht.begin();
  connectWiFi();
}

void loop() {
  const float temperature = dht.readTemperature();
  const float humidity = dht.readHumidity();
  if (isnan(temperature) || isnan(humidity)) {
    Serial.println("DHT22 returned an invalid sample.");
  } else {
    postReading("temperature", temperature, 1);
    postReading("humidity", humidity, 1);
  }

  uint32_t adcTotal = 0;
  for (int i = 0; i < 10; i++) {
    adcTotal += analogRead(MQ2_ANALOG_PIN);
    delay(10);
  }
  const float mq2Adc = adcTotal / 10.0f;
  postReading("mq2", mq2Adc, 0);

  delay(SAMPLE_INTERVAL_MS);
}
