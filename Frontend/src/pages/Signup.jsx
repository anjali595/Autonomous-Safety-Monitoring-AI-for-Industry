import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowRight, ChevronLeft, KeyRound, Lock, Mail, User } from 'lucide-react';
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
        style={{ background: 'radial-gradient(circle, rgba(139,92,246,0.08), transparent)', top: '5%', left: '-10%' }} />
      <div className="absolute w-[250px] sm:w-[400px] h-[250px] sm:h-[400px] rounded-full blur-[100px] sm:blur-[160px] pointer-events-none orb-float-2"
        style={{ background: 'radial-gradient(circle, rgba(59,108,242,0.06), transparent)', bottom: '10%', right: '-5%' }} />
    </>
  );
}

export default function Signup({ onSignup, authConfigured, passwordAuthEnabled }) {
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [staffCode, setStaffCode] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const canRegister = passwordAuthEnabled || authConfigured;

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError('');
    if (password !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }
    setLoading(true);
    try {
      await onSignup({ name: name.trim(), email: email.trim(), password, staffCode: staffCode.trim() });
      if (passwordAuthEnabled) navigate('/');
    } catch (signupError) {
      setError(signupError.message);
    } finally {
      setLoading(false);
    }
  };

  const inputStyle = 'w-full pl-10 sm:pl-11 pr-4 py-3 sm:py-3.5 bg-white/[0.03] border border-white/[0.06] rounded-xl text-white placeholder-gray-600 focus:outline-none focus:border-blue-500/40 focus:bg-white/[0.05] transition-colors duration-200 text-sm';

  return (
    <div className="min-h-screen min-h-dvh bg-black flex flex-col lg:flex-row relative overflow-hidden">
      <GridBackground />
      <FloatingOrbs />
      <AuthFactoryPanel />

      <div className="flex-1 flex items-center justify-center relative z-10 px-4 sm:px-6 py-8 sm:py-12 lg:px-12">
        <div className="w-full max-w-[400px] login-fade-in" style={{ animationDelay: '0.3s' }}>
          <div className="lg:hidden mb-8 sm:mb-10">
            <Link to="/" className="inline-flex items-center gap-2 text-gray-500 hover:text-white transition-colors group mb-5 sm:mb-6">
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
            <h2 className="text-xl sm:text-2xl font-bold text-white mb-1.5 sm:mb-2 font-display">Create account</h2>
            <p className="text-xs sm:text-sm text-gray-500">
              Create an account to access your safety dashboard.
            </p>
          </div>

          {error && (
            <p role="alert" className="mb-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-xs text-red-200">
              {error}
            </p>
          )}

          {passwordAuthEnabled && (
            <form onSubmit={handleSubmit} className="space-y-4">
              <div>
                <label className="block text-[10px] sm:text-xs font-medium text-gray-400 mb-1.5 sm:mb-2 uppercase tracking-wider" htmlFor="signup-name">Full name</label>
                <div className="relative">
                  <User className="absolute left-3 sm:left-3.5 top-1/2 -translate-y-1/2 w-3.5 h-3.5 sm:w-4 sm:h-4 text-gray-600" />
                  <input id="signup-name" type="text" autoComplete="name" required maxLength={100} value={name}
                    onChange={(event) => setName(event.target.value)} placeholder="Your name" className={inputStyle} />
                </div>
              </div>

              <div>
                <label className="block text-[10px] sm:text-xs font-medium text-gray-400 mb-1.5 sm:mb-2 uppercase tracking-wider" htmlFor="signup-email">Email</label>
                <div className="relative">
                  <Mail className="absolute left-3 sm:left-3.5 top-1/2 -translate-y-1/2 w-3.5 h-3.5 sm:w-4 sm:h-4 text-gray-600" />
                  <input id="signup-email" type="email" autoComplete="email" required maxLength={254} value={email}
                    onChange={(event) => setEmail(event.target.value)} placeholder="name@company.com" className={inputStyle} />
                </div>
              </div>

              <div>
                <label className="block text-[10px] sm:text-xs font-medium text-gray-400 mb-1.5 sm:mb-2 uppercase tracking-wider" htmlFor="signup-staff-code">Staff code</label>
                <div className="relative">
                  <KeyRound className="absolute left-3 sm:left-3.5 top-1/2 -translate-y-1/2 w-3.5 h-3.5 sm:w-4 sm:h-4 text-gray-600" />
                  <input id="signup-staff-code" type="password" autoComplete="off" required maxLength={64} value={staffCode}
                    onChange={(event) => setStaffCode(event.target.value)} placeholder="Enter your staff code" className={inputStyle} />
                </div>
              </div>

              <div>
                <label className="block text-[10px] sm:text-xs font-medium text-gray-400 mb-1.5 sm:mb-2 uppercase tracking-wider" htmlFor="signup-password">Password</label>
                <div className="relative">
                  <Lock className="absolute left-3 sm:left-3.5 top-1/2 -translate-y-1/2 w-3.5 h-3.5 sm:w-4 sm:h-4 text-gray-600" />
                  <input id="signup-password" type="password" autoComplete="new-password" required minLength={8} maxLength={72}
                    value={password} onChange={(event) => setPassword(event.target.value)}
                    placeholder="At least 8 characters" className={inputStyle} />
                </div>
              </div>

              <div>
                <label className="block text-[10px] sm:text-xs font-medium text-gray-400 mb-1.5 sm:mb-2 uppercase tracking-wider" htmlFor="signup-confirm">Confirm password</label>
                <div className="relative">
                  <Lock className="absolute left-3 sm:left-3.5 top-1/2 -translate-y-1/2 w-3.5 h-3.5 sm:w-4 sm:h-4 text-gray-600" />
                  <input id="signup-confirm" type="password" autoComplete="new-password" required minLength={8} maxLength={72}
                    value={confirmPassword} onChange={(event) => setConfirmPassword(event.target.value)}
                    placeholder="Enter your password again" className={inputStyle} />
                </div>
              </div>

              <button type="submit" disabled={loading}
                className="w-full py-3 sm:py-3.5 bg-white text-black font-semibold rounded-xl hover:bg-gray-100 transition-colors duration-200 flex items-center justify-center gap-2 disabled:opacity-50 disabled:cursor-not-allowed text-sm">
                {loading ? (
                  <div className="w-4 h-4 border-2 border-black/20 border-t-black rounded-full animate-spin" />
                ) : (
                  <>Create Account <ArrowRight className="w-4 h-4" /></>
                )}
              </button>
            </form>
          )}

          {authConfigured && !passwordAuthEnabled && (
            <p role="status" className="rounded-xl border border-amber-500/20 bg-amber-500/10 p-4 text-xs text-amber-100">
              Registration through the organization identity provider must enforce the staff code there. Use password authentication to register with the platform’s staff-code check.
            </p>
          )}

          {!canRegister && (
            <p role="status" className="rounded-xl border border-amber-500/20 bg-amber-500/10 p-4 text-xs text-amber-100">
              Configure `VITE_AUTH_MODE=password` or the organization identity provider to enable registration.
            </p>
          )}

          {passwordAuthEnabled && (
            <p className="mt-4 text-center text-[9px] sm:text-[10px] leading-relaxed text-gray-500">
              Passwords are stored securely as salted hashes.
            </p>
          )}

          <div className="mt-6 sm:mt-8 pt-4 sm:pt-6 border-t border-white/[0.05]">
            <p className="text-xs sm:text-sm text-gray-500 text-center">
              Already have an account?{' '}
              <Link to="/login" className="text-white font-medium hover:text-blue-400 transition-colors">Sign in</Link>
            </p>
          </div>
        </div>
      </div>
    </div>
  );
}
