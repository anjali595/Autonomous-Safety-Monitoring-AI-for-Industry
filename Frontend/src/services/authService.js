import Keycloak from 'keycloak-js';

const settings = {
  url: import.meta.env.VITE_KEYCLOAK_URL,
  realm: import.meta.env.VITE_KEYCLOAK_REALM,
  clientId: import.meta.env.VITE_KEYCLOAK_CLIENT_ID,
};

const configured = Object.values(settings).every((value) => typeof value === 'string' && value.trim());
const demoEnabled = !configured
  && (import.meta.env.DEV || import.meta.env.VITE_AUTH_MODE === 'demo')
  && import.meta.env.VITE_AUTH_MODE !== 'oidc';
let keycloak;
let initialization;

export function isAuthConfigured() {
  return configured;
}

export function isDemoAuthEnabled() {
  return demoEnabled;
}

export function initializeAuth() {
  if (demoEnabled) return Promise.resolve(false);
  if (!configured) return Promise.reject(new Error('Keycloak sign-in is not configured for this deployment.'));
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
  if (!keycloak?.authenticated) return Promise.resolve(null);
  return keycloak.updateToken(30).then(() => keycloak.token);
}

export function getCurrentUser() {
  if (!keycloak?.authenticated) return null;
  const claims = keycloak.tokenParsed || {};
  const realmRoles = claims.realm_access?.roles || [];
  return {
    name: claims.name || claims.preferred_username || claims.email || 'User',
    role: ['SAFETY_ADMIN', 'SAFETY_OPERATOR', 'SAFETY_VIEWER'].find((role) => realmRoles.includes(role)) || 'User',
  };
}

export function signIn({ register = false } = {}) {
  if (demoEnabled) return Promise.resolve('demo');
  if (!keycloak || !configured) {
    return Promise.reject(new Error('Configure Keycloak before enabling production sign-in.'));
  }
  return keycloak.login({
    action: register ? 'register' : undefined,
    redirectUri: window.location.origin,
  });
}

export function signOut() {
  if (!keycloak?.authenticated) return Promise.resolve();
  return keycloak.logout({ redirectUri: window.location.origin });
}
