import { apiRequest } from './apiClient';

export async function ingestDemoSensorReadings(readings) {
  return apiRequest('/sensors/readings/demo', {
    method: 'POST',
    body: readings,
  });
}

export async function importDemoSensorFile(file, siteId) {
  const body = new FormData();
  body.append('file', file);
  body.append('siteId', siteId);
  return apiRequest('/sensors/readings/import', { method: 'POST', body });
}

export async function importModelFeatureFile(file, siteId) {
  const body = new FormData();
  body.append('file', file);
  body.append('siteId', siteId);
  return apiRequest('/ml/sensor-predictions/import', { method: 'POST', body });
}

export async function recordBrowserSensorPredictions(siteId, predictions) {
  const stored = await apiRequest('/ml/sensor-predictions/browser', {
    method: 'POST',
    body: {
      siteId,
      predictions: predictions.map(({ prediction, ...item }) => ({
        ...item,
        prediction: String(prediction),
      })),
    },
  });
  return stored.map((prediction, index) => ({ ...prediction, row: index + 1 }));
}

export async function getModelPredictionHistory(siteId) {
  return apiRequest(`/ml/sensor-predictions/history?siteId=${encodeURIComponent(siteId)}`);
}

export async function predictVisionMedia(file, cameraId, zone, siteId) {
  const body = new FormData();
  const mediaType = file.type.startsWith('video/') ? 'video' : 'image';
  body.append(mediaType, file);
  body.append('cameraId', cameraId);
  body.append('zone', zone);
  body.append('siteId', siteId);
  return apiRequest('/vision/predictions', { method: 'POST', body });
}

export async function createDemoVisionEvent(request) {
  return apiRequest('/vision/events', { method: 'POST', body: request });
}

export async function createDemoVisionEvents(requests) {
  if (!requests.length) return [];
  return apiRequest('/vision/events/batch', { method: 'POST', body: requests });
}

export async function getMlStatus() {
  return apiRequest('/ml/status');
}
