import { getAccessToken } from './authService';

const configuredApiBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim();
const API_BASE_URL = (
  configuredApiBaseUrl && !configuredApiBaseUrl.includes('<')
    ? configuredApiBaseUrl
    : import.meta.env.DEV
      ? 'http://localhost:8080/api/v1'
      : '/api/v1'
)
  .replace(/\/+$/, '');

export async function apiRequest(path, { method = 'GET', body, ...options } = {}) {
  if (!API_BASE_URL) {
    throw new Error('Backend API is not configured. Set VITE_API_BASE_URL to your deployed backend URL ending in /api/v1.');
  }

  const headers = new Headers(options.headers || {});
  const isFormData = typeof FormData !== 'undefined' && body instanceof FormData;
  if (body !== undefined && !isFormData) headers.set('Content-Type', 'application/json');
  const accessToken = await getAccessToken();
  if (accessToken) headers.set('Authorization', `Bearer ${accessToken}`);

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    method,
    headers,
    body: body === undefined ? undefined : isFormData ? body : JSON.stringify(body),
  });

  if (response.status === 204) return null;

  const contentType = response.headers.get('content-type') || '';
  const payload = contentType.includes('application/json')
    ? await response.json()
    : await response.text();

  if (!response.ok) {
    const validationMessage = payload?.validationErrors
      ? Object.values(payload.validationErrors).join(', ')
      : '';
    const message = payload?.message || validationMessage || `Backend request failed (${response.status})`;
    const error = new Error(message);
    error.status = response.status;
    error.details = payload;
    throw error;
  }

  return payload;
}

export function queryString(filters) {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(filters)) {
    if (value && value !== 'all') params.set(key, value);
  }
  const query = params.toString();
  return query ? `?${query}` : '';
}
