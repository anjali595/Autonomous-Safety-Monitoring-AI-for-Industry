const configuredApiBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim();

export const API_BASE_URL = (
  configuredApiBaseUrl && !configuredApiBaseUrl.includes('<')
    ? configuredApiBaseUrl
    : import.meta.env.DEV
      ? 'http://localhost:8080/api/v1'
      : '/api/v1'
).replace(/\/+$/, '');
