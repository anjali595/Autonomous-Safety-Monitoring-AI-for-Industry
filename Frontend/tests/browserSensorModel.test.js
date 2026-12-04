import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';
import { parseSensorFeatureFile, predictSensorRows } from '../src/services/browserSensorModel.js';

const model = JSON.parse(await readFile(
  new URL('../public/models/sensor-model.json', import.meta.url),
  'utf8',
));
const exampleFeatures = {
  'Temperature[C]': 25,
  'Humidity[%]': 50,
  'TVOC[ppb]': 200,
  'eCO2[ppm]': 400,
  'Raw H2': 13000,
  'Raw Ethanol': 19000,
  'Pressure[hPa]': 939,
  'PM1.0': 1.2,
  'PM2.5': 2.4,
  'NC0.5': 8.2,
  'NC1.0': 1.5,
  'NC2.5': 0.3,
};

test('browser forest reproduces the trained sklearn prediction and probabilities', () => {
  const result = predictSensorRows(model, [exampleFeatures]).predictions[0];
  assert.equal(result.prediction, 1);
  assert.equal(result.targetName, 'Fire Alarm');
  assert.ok(Math.abs(result.probabilities['0'] - 0.395) < 1e-12);
  assert.ok(Math.abs(result.probabilities['1'] - 0.605) < 1e-12);
  assert.deepEqual(result.features, exampleFeatures);
});

test('parses model CSV rows with headers in a different order', async () => {
  const csv = [
    'Humidity[%],Temperature[C]',
    '50,25',
  ].join('\n');
  const file = { name: 'features.csv', size: csv.length, text: async () => csv };
  assert.deepEqual(await parseSensorFeatureFile(file), [{
    'Humidity[%]': 50,
    'Temperature[C]': 25,
  }]);
});

test('rejects non-finite model feature values', async () => {
  const json = JSON.stringify([{ features: { Temperature: 25, Humidity: Number.NaN } }]);
  const file = { name: 'features.json', size: json.length, text: async () => json };
  await assert.rejects(() => parseSensorFeatureFile(file), /must be a finite number/);
});
