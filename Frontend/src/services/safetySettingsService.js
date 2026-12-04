import { apiRequest } from './apiClient';

export function getSafetySettings() {
  return apiRequest('/safety-settings');
}

export function saveSafetySettings(settings) {
  return apiRequest('/safety-settings', { method: 'PUT', body: settings });
}
