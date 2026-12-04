import Keycloak from 'keycloak-js';
import { API_BASE_URL } from './apiBaseUrl';

const settings = {
  url: import.meta.env.VITE_KEYCLOAK_URL,
  realm: import.meta.env.VITE_KEYCLOAK_REALM,
  clientId: import.meta.env.VITE_KEYCLOAK_CLIENT_ID,
};
const configured = Object.values(settings).every((value) => typeof value === 'string' && value.trim());
const passwordAuthEnabled = !configured
  && (import.meta.env.DEV || import.meta.env.VITE_AUTH_MODE === 'password');
const sessionKey = 'ig-auth-session';
let keycloak;
let initialization;

function readSession() {
  const rawSession = sessionStorage.getItem(sessionKey);
  if (!rawSession) return null;

  try {
    const session = JSON.parse(rawSession);
    if (session.expiresAt <= Date.now() || !session.accessToken || !session.user) {
      sessionStorage.removeItem(sessionKey);
      return null;
    }
    return session;
  } catch (error) {
    if (!(error instanceof SyntaxError)) throw error;
    sessionStorage.removeItem(sessionKey);
    return null;
  }
}

function saveSession(response) {
  const session = {
    accessToken: response.accessToken,
    expiresAt: Date.now() + response.expiresIn * 1000,
    user: response.user,
  };
  sessionStorage.setItem(sessionKey, JSON.stringify(session));
  return session;
}

async function accountRequest(path, { method = 'POST', body, accessToken } = {}) {
  const headers = {};
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;
  const response = await fetch(`${API_BASE_URL}/auth/${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const contentType = response.headers.get('content-type') || '';
  const payload = contentType.includes('application/json')
    ? await response.json()
    : await response.text();

  if (!response.ok) {
    const message = payload?.message || payload?.detail
      || (typeof payload === 'string' ? payload : '')
      || `Account request failed (${response.status})`;
    const error = new Error(message);
    error.status = response.status;
    throw error;
  }
  return payload;
}

export function isAuthConfigured() {
  return configured;
}

export function isPasswordAuthEnabled() {
  return passwordAuthEnabled;
}

export async function initializeAuth() {
  if (passwordAuthEnabled) {
    const session = readSession();
    if (!session) return false;
    try {
      const user = await accountRequest('me', { method: 'GET', accessToken: session.accessToken });
      sessionStorage.setItem(sessionKey, JSON.stringify({ ...session, user }));
      return true;
    } catch (error) {
      sessionStorage.removeItem(sessionKey);
      if (error.status === 401 || error.status === 404) return false;
      throw error;
    }
  }
  if (!configured) throw new Error('Configure password authentication or Keycloak for this deployment.');
  if (!initialization) {
    keycloak = new Keycloak(settings);
    initialization = keycloak.init({
      onLoad: 'check-sso',
      pkceMethod: 'S256',
      checkLoginIframe: false,
    });
  }
  return initialization;
}

export function getAccessToken() {
  if (passwordAuthEnabled) return Promise.resolve(readSession()?.accessToken || null);
  if (!keycloak?.authenticated) return Promise.resolve(null);
  return keycloak.updateToken(30).then(() => keycloak.token);
}

export function getCurrentUser() {
  if (passwordAuthEnabled) return readSession()?.user || null;
  if (!keycloak?.authenticated) return null;
  const claims = keycloak.tokenParsed || {};
  const realmRoles = claims.realm_access?.roles || [];
  return {
    name: claims.name || claims.preferred_username || claims.email || 'User',
    role: ['SAFETY_ADMIN', 'SAFETY_OPERATOR', 'SAFETY_VIEWER'].find((role) => realmRoles.includes(role)) || 'User',
  };
}

export async function signIn({ name, email, password, staffCode, register = false } = {}) {
  if (passwordAuthEnabled) {
    const response = await accountRequest(register ? 'register' : 'login', {
      body: register ? { name, email, password, staffCode } : { email, password },
    });
    saveSession(response);
    return response;
  }
  if (register) {
    return Promise.reject(new Error(
      'Staff-code-protected registration requires password authentication. Enable VITE_AUTH_MODE=password or enforce the staff code in your identity provider.',
    ));
  }
  if (!keycloak || !configured) {
    return Promise.reject(new Error('Configure Keycloak before enabling sign-in.'));
  }
  return keycloak.login({
    action: register ? 'register' : undefined,
    redirectUri: window.location.origin,
  });
}

export function signOut() {
  sessionStorage.removeItem(sessionKey);
  if (!keycloak?.authenticated) return Promise.resolve();
  return keycloak.logout({ redirectUri: window.location.origin });
}
