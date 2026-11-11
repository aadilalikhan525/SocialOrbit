import { useState, useEffect } from 'react';
import { AlertCircle, ArrowRight, ArrowLeft, Lock, Mail, User, Loader2 } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { SocialOrbitLogo } from '../components/SocialOrbitLogo';

export function AuthPage({ initialMode = 'login', onNavigate }) {
  const [isRegister, setIsRegister] = useState(initialMode === 'register');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [validationError, setValidationError] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const { login, register, authError, setAuthError } = useAuth();

  useEffect(() => {
    setIsRegister(initialMode === 'register');
    setValidationError('');
    setAuthError(null);
  }, [initialMode, setAuthError]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setValidationError('');
    setAuthError(null);

    const cleanEmail = email.trim().toLowerCase();
    if (!cleanEmail) {
      setValidationError('Email address is required.');
      return;
    }

    if (!password) {
      setValidationError('Password is required.');
      return;
    }

    if (isRegister) {
      if (!fullName.trim()) {
        setValidationError('Full name is required.');
        return;
      }
      if (password.length < 6) {
        setValidationError('Password must be at least 6 characters.');
        return;
      }
      if (password !== confirmPassword) {
        setValidationError('Passwords do not match.');
        return;
      }
    }

    setIsSubmitting(true);
    try {
      if (isRegister) {
        await register(fullName.trim(), cleanEmail, password);
      } else {
        await login(cleanEmail, password);
      }
    } catch {
      // Error handled via AuthContext authError
    } finally {
      setIsSubmitting(false);
    }
  };

  const toggleMode = () => {
    const nextMode = !isRegister;
    setIsRegister(nextMode);
    setValidationError('');
    setAuthError(null);
    if (onNavigate) {
      onNavigate(nextMode ? '/register' : '/login');
    }
  };

  return (
    <div className="auth-container">
      <div className="auth-card">
        {onNavigate && (
          <div className="auth-back-row">
            <button
              type="button"
              className="auth-back-btn"
              onClick={() => onNavigate('/')}
              title="Return to SocialOrbit Home"
            >
              <ArrowLeft size={15} />
              <span>Back to SocialOrbit</span>
            </button>
          </div>
        )}

        <div className="auth-header">
          <div className="auth-brand-wrapper" style={{ display: 'flex', justifyContent: 'center', marginBottom: '16px' }}>
            <SocialOrbitLogo size={54} />
          </div>
          <h2 className="auth-title" style={{ display: 'flex', alignItems: 'baseline', justifyContent: 'center', gap: '2px', letterSpacing: '-0.03em' }}>
            <span>Social</span>
            <span style={{ color: '#4b5563', fontWeight: 600 }}>Orbit</span>
          </h2>
          <p className="auth-subtitle">
            {isRegister
              ? 'Create your account to start managing social channels'
              : 'Sign in to your multi-platform management workspace'}
          </p>
        </div>

        <div className="auth-toggle">
          <button
            type="button"
            className={`auth-toggle-tab ${!isRegister ? 'active' : ''}`}
            onClick={() => {
              if (!isSubmitting) {
                setIsRegister(false);
                if (onNavigate) onNavigate('/login');
              }
            }}
          >
            Sign In
          </button>
          <button
            type="button"
            className={`auth-toggle-tab ${isRegister ? 'active' : ''}`}
            onClick={() => {
              if (!isSubmitting) {
                setIsRegister(true);
                if (onNavigate) onNavigate('/register');
              }
            }}
          >
            Create Account
          </button>
        </div>

        {(validationError || authError) && (
          <div className="auth-error-banner">
            <AlertCircle size={16} className="error-icon" />
            <span>{validationError || authError}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="auth-form">
          {isRegister && (
            <div className="form-group">
              <label htmlFor="fullName" className="form-label">
                Full Name
              </label>
              <div className="input-with-icon">
                <User size={16} className="input-icon" />
                <input
                  id="fullName"
                  type="text"
                  className="form-input"
                  placeholder="e.g. Jane Doe"
                  value={fullName}
                  onChange={(e) => setFullName(e.target.value)}
                  disabled={isSubmitting}
                  autoComplete="name"
                  required
                />
              </div>
            </div>
          )}

          <div className="form-group">
            <label htmlFor="email" className="form-label">
              Email Address
            </label>
            <div className="input-with-icon">
              <Mail size={16} className="input-icon" />
              <input
                id="email"
                type="email"
                className="form-input"
                placeholder="you@company.com"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                disabled={isSubmitting}
                autoComplete="email"
                required
              />
            </div>
          </div>

          <div className="form-group">
            <label htmlFor="password" className="form-label">
              Password
            </label>
            <div className="input-with-icon">
              <Lock size={16} className="input-icon" />
              <input
                id="password"
                type="password"
                className="form-input"
                placeholder="Enter password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                disabled={isSubmitting}
                autoComplete={isRegister ? 'new-password' : 'current-password'}
                required
              />
            </div>
          </div>

          {isRegister && (
            <div className="form-group">
              <label htmlFor="confirmPassword" className="form-label">
                Confirm Password
              </label>
              <div className="input-with-icon">
                <Lock size={16} className="input-icon" />
                <input
                  id="confirmPassword"
                  type="password"
                  className="form-input"
                  placeholder="Repeat your password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  disabled={isSubmitting}
                  autoComplete="new-password"
                  required
                />
              </div>
            </div>
          )}

          <button
            type="submit"
            className="btn-primary auth-submit-btn"
            disabled={isSubmitting}
          >
            {isSubmitting ? (
              <>
                <Loader2 size={16} className="spinner" />
                <span>Processing...</span>
              </>
            ) : (
              <>
                <span>{isRegister ? 'Register Account' : 'Sign In'}</span>
                <ArrowRight size={16} />
              </>
            )}
          </button>
        </form>

        <div className="auth-footer">
          <p>
            {isRegister ? 'Already have an account?' : "Don't have an account?"}{' '}
            <button type="button" className="auth-link-btn" onClick={toggleMode}>
              {isRegister ? 'Sign in here' : 'Register now'}
            </button>
          </p>
        </div>
      </div>
    </div>
  );
}
