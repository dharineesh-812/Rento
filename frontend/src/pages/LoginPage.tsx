import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ApiClientError, toFieldErrorMap } from '../api/client';
import { useAuth } from '../auth/useAuth';
import { AlertBanner } from '../components/AlertBanner';
import { validateLogin } from '../utils/validation';

function safeNextPath(state: unknown, role: string): string {
  if (
    typeof state === 'object' &&
    state !== null &&
    'from' in state &&
    typeof (state as { from?: unknown }).from === 'string'
  ) {
    const candidate = (state as { from: string }).from;
    if (candidate.startsWith('/') && !candidate.startsWith('//')) {
      return candidate;
    }
  }
  if (role === 'OWNER') return '/owner/properties';
  if (role === 'ADMIN') return '/admin/properties';
  return '/account';
}

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [clientErrors, setClientErrors] = useState<Record<string, string>>({});
  const [serverFieldErrors, setServerFieldErrors] = useState<
    Record<string, string>
  >({});
  const [serverError, setServerError] = useState<{
    code?: string;
    message: string;
  } | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const mergedErrors = { ...serverFieldErrors, ...clientErrors };

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setServerError(null);
    setServerFieldErrors({});

    const errors = validateLogin({ email, password });
    setClientErrors(errors);
    if (Object.keys(errors).length > 0) return;

    setIsSubmitting(true);
    try {
      const user = await login({ email: email.trim(), password });
      navigate(safeNextPath(location.state, user.role), { replace: true });
    } catch (err) {
      if (err instanceof ApiClientError) {
        setServerFieldErrors(toFieldErrorMap(err));
        setServerError({ code: err.code, message: err.message });
      } else {
        setServerError({
          message: 'Unable to sign in right now. Please try again.',
        });
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="container auth-shell">
      <section className="card auth-card" aria-labelledby="login-heading">
        <p className="eyebrow">Welcome back</p>
        <h1 id="login-heading">Log in to Rento</h1>
        <p className="muted">
          Use your email and password. Sessions are secured with an HttpOnly
          cookie.
        </p>

        {serverError && (
          <AlertBanner
            tone="error"
            title={
              serverError.code === 'TOO_MANY_REQUESTS'
                ? 'Too many attempts'
                : serverError.code === 'ACCOUNT_SUSPENDED'
                  ? 'Account suspended'
                  : 'Sign-in failed'
            }
            code={serverError.code}
          >
            {serverError.message}
          </AlertBanner>
        )}

        <form
          className="form-stack"
          onSubmit={(e) => void handleSubmit(e)}
          noValidate
        >
          <div className="field">
            <label htmlFor="login-email">Email address</label>
            <input
              id="login-email"
              name="email"
              type="email"
              autoComplete="email"
              value={email}
              onChange={(e) => {
                setEmail(e.target.value);
                setClientErrors((prev) => ({ ...prev, email: '' }));
              }}
              disabled={isSubmitting}
              aria-invalid={Boolean(mergedErrors.email)}
              aria-describedby={mergedErrors.email ? 'login-email-err' : undefined}
            />
            {mergedErrors.email && (
              <p id="login-email-err" className="field__error">
                {mergedErrors.email}
              </p>
            )}
          </div>

          <div className="field">
            <label htmlFor="login-password">Password</label>
            <input
              id="login-password"
              name="password"
              type="password"
              autoComplete="current-password"
              value={password}
              onChange={(e) => {
                setPassword(e.target.value);
                setClientErrors((prev) => ({ ...prev, password: '' }));
              }}
              disabled={isSubmitting}
              aria-invalid={Boolean(mergedErrors.password)}
              aria-describedby={
                mergedErrors.password ? 'login-password-err' : undefined
              }
            />
            {mergedErrors.password && (
              <p id="login-password-err" className="field__error">
                {mergedErrors.password}
              </p>
            )}
          </div>

          <button
            type="submit"
            className="btn btn--primary btn--full"
            disabled={isSubmitting}
          >
            {isSubmitting ? 'Signing in…' : 'Log in'}
          </button>
        </form>

        <p className="auth-card__footer muted small">
          New to Rento? <Link to="/register">Create a free account</Link>
        </p>
      </section>
    </div>
  );
}
