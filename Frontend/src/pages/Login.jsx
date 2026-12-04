import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { ArrowRight, ChevronLeft } from 'lucide-react';
import AuthFactoryPanel from '../components/ui/AuthFactoryPanel';

function GridBackground() {
  return (
    <div className="absolute inset-0 overflow-hidden pointer-events-none login-grid-fade">
      {Array.from({ length: 12 }).map((_, i) => (
        <div key={`h-${i}`} className="absolute left-0 right-0 h-px bg-gradient-to-r from-transparent via-white/[0.03] to-transparent" style={{ top: `${(i + 1) * 8}%` }} />
      ))}
      {Array.from({ length: 12 }).map((_, i) => (
        <div key={`v-${i}`} className="absolute top-0 bottom-0 w-px bg-gradient-to-b from-transparent via-white/[0.03] to-transparent" style={{ left: `${(i + 1) * 8}%` }} />
      ))}
    </div>
  );
}

function FloatingOrbs() {
  return (
    <>
      <div className="absolute w-[300px] sm:w-[500px] h-[300px] sm:h-[500px] rounded-full blur-[120px] sm:blur-[200px] pointer-events-none orb-float-1"
        style={{ background: 'radial-gradient(circle, rgba(59,108,242,0.08), transparent)', top: '10%', right: '-10%' }} />
      <div className="absolute w-[250px] sm:w-[400px] h-[250px] sm:h-[400px] rounded-full blur-[100px] sm:blur-[160px] pointer-events-none orb-float-2"
        style={{ background: 'radial-gradient(circle, rgba(16,185,129,0.06), transparent)', bottom: '5%', left: '-5%' }} />
    </>
  );
}

export default function Login({ onLogin, authConfigured, demoMode, error }) {
  const navigate = useNavigate();
  const [loading, setLoading] = useState(false);
  const [requestError, setRequestError] = useState('');

  const handleSubmit = async () => {
    setRequestError('');
    setLoading(true);
    try {
      await onLogin();
      if (demoMode) navigate('/');
    } catch (signInError) {
      setRequestError(signInError.message);
    } finally {
      setLoading(false);
    }
  };

  const handleProviderLogin = async () => {
    setRequestError('');
    try {
      await onLogin();
    } catch (signInError) {
      setRequestError(signInError.message);
    }
  };

  return (
    <div className="min-h-screen min-h-dvh bg-black flex flex-col lg:flex-row relative overflow-hidden">
      <GridBackground />
      <FloatingOrbs />

      <AuthFactoryPanel />

      {/* ─── Right Panel: Login Form ─── */}
      <div className="flex-1 flex items-center justify-center relative z-10 px-4 sm:px-6 py-8 sm:py-12 lg:px-12">
        <div className="w-full max-w-[400px] login-fade-in" style={{ animationDelay: '0.3s' }}>
          {/* Mobile header */}
          <div className="lg:hidden mb-8 sm:mb-10">
            <Link to="/" className="inline-flex items-center gap-2 text-gray-500 hover:text-white transition-colors group mb-5 sm:mb-6 block">
              <ChevronLeft className="w-4 h-4 group-hover:-translate-x-0.5 transition-transform" />
              <span className="text-sm font-medium">Back</span>
            </Link>
            <div className="flex items-center gap-2.5 sm:gap-3">
              <img src="/logo.png" alt="IndustrialGuard AI" className="w-9 h-9 sm:w-10 sm:h-10 object-contain" />
              <div>
                <h1 className="text-base sm:text-lg font-bold text-white font-display">IndustrialGuard</h1>
                <p className="text-[8px] sm:text-[10px] text-blue-400 font-semibold tracking-[0.15em] sm:tracking-[0.2em] uppercase">AI Platform</p>
              </div>
            </div>
          </div>

          <div className="mb-6 sm:mb-8">
            <h2 className="text-xl sm:text-2xl font-bold text-white mb-1.5 sm:mb-2 font-display">Sign in</h2>
            <p className="text-xs sm:text-sm text-gray-500">
              {demoMode
                ? 'Identity verification is not configured for this deployment.'
                : 'Continue with your organization account through Keycloak.'}
            </p>
          </div>

          {(error || requestError) && (
            <p role="alert" className="mb-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-xs text-red-200">
              {requestError || error}
            </p>
          )}

          {demoMode && (
            <div className="space-y-4">
              <p role="status" className="rounded-xl border border-amber-500/20 bg-amber-500/10 p-4 text-xs leading-relaxed text-amber-100">
                Dashboard access is not protected by a user account in this deployment.
              </p>
              <button type="button" onClick={handleSubmit} disabled={loading}
              className="w-full py-3 sm:py-3.5 bg-white text-black font-semibold rounded-xl hover:bg-gray-100 transition-colors duration-200 flex items-center justify-center gap-2 disabled:opacity-50 disabled:cursor-not-allowed text-sm">
              {loading ? (
                <div className="w-4 h-4 border-2 border-black/20 border-t-black rounded-full animate-spin" />
              ) : (
                <>Continue to Dashboard <ArrowRight className="w-4 h-4" /></>
              )}
              </button>
            </div>
          )}

          {!demoMode && authConfigured && (
            <button type="button" onClick={handleProviderLogin}
              className="w-full py-3 sm:py-3.5 bg-white text-black font-semibold rounded-xl hover:bg-gray-100 transition-colors duration-200 flex items-center justify-center gap-2 text-sm">
              Continue with Keycloak <ArrowRight className="w-4 h-4" />
            </button>
          )}

          {!demoMode && !authConfigured && (
            <p role="status" className="rounded-xl border border-amber-500/20 bg-amber-500/10 p-4 text-xs text-amber-100">
              Configure the VITE_KEYCLOAK_URL, VITE_KEYCLOAK_REALM, and VITE_KEYCLOAK_CLIENT_ID deployment settings.
            </p>
          )}

          <div className="mt-6 sm:mt-8 pt-4 sm:pt-6 border-t border-white/[0.05]">
            <p className="text-xs sm:text-sm text-gray-500 text-center">
              Don't have an account?{' '}
              <Link to="/signup" className="text-white font-medium hover:text-blue-400 transition-colors">Sign up</Link>
            </p>
          </div>

          <p className="mt-4 sm:mt-6 text-center text-[9px] sm:text-[10px] text-gray-700 login-fade-in" style={{ animationDelay: '1s' }}>
            {demoMode
              ? 'Do not enter personal or confidential information.'
              : 'Your organization identity provider handles sign-in and password reset.'}
          </p>
        </div>
      </div>
    </div>
  );
}
