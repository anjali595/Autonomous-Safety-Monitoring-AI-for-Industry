
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { useState, useEffect } from 'react';
import AppLayout from './components/layout/AppLayout';
import Home from './pages/Home';
import Login from './pages/Login';
import Signup from './pages/Signup';
import Dashboard from './pages/Dashboard';
import Sensors from './pages/Sensors';
import Alerts from './pages/Alerts';
import Incidents from './pages/Incidents';
import IncidentDetail from './pages/IncidentDetail';
import Analytics from './pages/Analytics';
import Settings from './pages/Settings';
import EmergencyContacts from './pages/EmergencyContacts';
import DemoLab from './pages/DemoLab';
import { getRiskAssessment } from './services/riskService';
import { getSites } from './services/siteService';
import {
  getCurrentUser,
  initializeAuth,
  isAuthConfigured,
  isPasswordAuthEnabled,
  signIn,
  signOut,
} from './services/authService';

const guestUser = { name: 'Guest User', role: 'Identity not verified' };

export default function App() {
  const [authenticated, setAuthenticated] = useState(false);
  const [authReady, setAuthReady] = useState(false);
  const [authError, setAuthError] = useState('');
  const [selectedSite, setSelectedSite] = useState(() => localStorage.getItem('ig-selected-site') || 'plant-a');
  const [sites, setSites] = useState([]);
  const [sitesLoaded, setSitesLoaded] = useState(false);
  const [siteLoadAttempt, setSiteLoadAttempt] = useState(0);
  const [siteLoadError, setSiteLoadError] = useState('');
  const [currentUser, setCurrentUser] = useState(guestUser);
  const [systemState, setSystemState] = useState(null);
  const [darkMode, setDarkMode] = useState(() => localStorage.getItem('ig-darkMode') !== 'false');

  useEffect(() => {
    let active = true;
    initializeAuth()
      .then((signedIn) => {
        if (!active) return;
        setAuthenticated(signedIn);
        setCurrentUser(getCurrentUser() || guestUser);
        setAuthError('');
      })
      .catch((error) => {
        if (active) setAuthError(error.message);
      })
      .finally(() => {
        if (active) setAuthReady(true);
      });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (!authenticated) {
      setSites([]);
      setSitesLoaded(false);
      setSiteLoadError('');
      return undefined;
    }
    let active = true;
    setSitesLoaded(false);
    getSites()
      .then((availableSites) => {
        if (!active) return;
        setSites(availableSites);
        setSitesLoaded(true);
        setSiteLoadError('');
        setSelectedSite((current) => availableSites.some((site) => site.id === current)
          ? current
          : availableSites[0]?.id || '');
      })
      .catch((error) => {
        if (active) {
          setSitesLoaded(true);
          setSiteLoadError(error.message);
        }
      });
    return () => { active = false; };
  }, [authenticated, siteLoadAttempt]);

  useEffect(() => {
    if (selectedSite) localStorage.setItem('ig-selected-site', selectedSite);
  }, [selectedSite]);

  useEffect(() => {
    localStorage.setItem('ig-darkMode', JSON.stringify(darkMode));
    if (darkMode) {
      document.documentElement.classList.add('dark');
    } else {
      document.documentElement.classList.remove('dark');
    }
    document.documentElement.style.colorScheme = darkMode ? 'dark' : 'light';
  }, [darkMode]);

  useEffect(() => {
    if (!authenticated || !sitesLoaded || !selectedSite
      || !sites.some((site) => site.id === selectedSite)) {
      setSystemState(null);
      return undefined;
    }
    let active = true;
    async function refreshSystemState() {
      try {
        const risk = await getRiskAssessment(selectedSite);
        if (active) setSystemState(risk?.state || null);
      } catch {
        if (active) setSystemState('UNAVAILABLE');
      }
    }

    refreshSystemState();
    const interval = setInterval(refreshSystemState, 8000);
    return () => {
      active = false;
      clearInterval(interval);
    };
  }, [authenticated, selectedSite, sites, sitesLoaded]);

  const handleLogin = async (credentials) => {
    setAuthError('');
    try {
      const session = await signIn(credentials);
      if (session?.user) {
        setCurrentUser(session.user);
        setAuthenticated(true);
      }
    } catch (error) {
      setAuthError(error.message);
      throw error;
    }
  };

  const handleSignup = async (credentials) => {
    setAuthError('');
    try {
      const session = await signIn({ ...credentials, register: true });
      if (session?.user) {
        setCurrentUser(session.user);
        setAuthenticated(true);
      }
    } catch (error) {
      setAuthError(error.message);
      throw error;
    }
  };

  const handleLogout = async () => {
    if (isAuthConfigured()) {
      await signOut();
      return;
    }
    await signOut();
    setAuthenticated(false);
    setCurrentUser(guestUser);
  };

  const handleSiteCreated = (site) => {
    setSites((current) => [...current.filter((item) => item.id !== site.id), site]
      .sort((left, right) => left.name.localeCompare(right.name)));
    setSelectedSite(site.id);
    setSiteLoadError('');
  };

  if (!authReady) {
    return (
      <div className="min-h-screen bg-black text-white flex items-center justify-center">
        <p className="text-sm text-gray-400">Connecting to secure sign-in...</p>
      </div>
    );
  }

  if (!authenticated) {
    return (
      <BrowserRouter>
        <Routes>
          <Route
            path="/login"
            element={
              <Login
                onLogin={handleLogin}
                authConfigured={isAuthConfigured()}
                passwordAuthEnabled={isPasswordAuthEnabled()}
                error={authError}
              />
            }
          />
          <Route
            path="/signup"
            element={
              <Signup
                onSignup={handleSignup}
                authConfigured={isAuthConfigured()}
                passwordAuthEnabled={isPasswordAuthEnabled()}
                error={authError}
              />
            }
          />
          <Route path="*" element={<Home onLogin={handleLogin} darkMode={darkMode} setDarkMode={setDarkMode} />} />
        </Routes>
      </BrowserRouter>
    );
  }

  if (!sitesLoaded) {
    return (
      <div className="min-h-screen bg-black text-white flex items-center justify-center">
        <p className="text-sm text-gray-400">Loading sites...</p>
      </div>
    );
  }

  if (siteLoadError) {
    return (
      <div className="min-h-screen bg-black text-white flex flex-col items-center justify-center gap-4 px-6 text-center">
        <p className="text-sm text-red-300">Unable to load sites: {siteLoadError}</p>
        <button
          type="button"
          onClick={() => setSiteLoadAttempt((attempt) => attempt + 1)}
          className="rounded-lg bg-white px-4 py-2 text-sm font-semibold text-black"
        >
          Retry
        </button>
        <button type="button" onClick={handleLogout} className="text-sm text-gray-400 underline">
          Sign out
        </button>
      </div>
    );
  }

  return (
    <BrowserRouter>
      <Routes>
        <Route
          element={
            <AppLayout
              selectedSite={selectedSite}
              onSiteChange={setSelectedSite}
              sites={sites}
              siteLoadError={siteLoadError}
              onSiteCreated={handleSiteCreated}
              systemState={systemState}
              currentUser={currentUser}
              darkMode={darkMode}
              setDarkMode={setDarkMode}
              onLogout={handleLogout}
            />
          }
        >
          <Route index element={<Dashboard />} />
          <Route path="/sensors" element={<Sensors />} />
          <Route path="/alerts" element={<Alerts />} />
          <Route path="/incidents" element={<Incidents />} />
          <Route path="/incidents/:id" element={<IncidentDetail />} />
          <Route path="/analytics" element={<Analytics />} />
          <Route path="/settings" element={<Settings />} />
          <Route path="/emergency-contacts" element={<EmergencyContacts />} />
          <Route path="/data-lab" element={<DemoLab />} />
          <Route path="/demo" element={<Navigate to="/data-lab" replace />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Route>
      </Routes>
    </BrowserRouter>
  );
}
