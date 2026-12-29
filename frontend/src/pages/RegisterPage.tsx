import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ApiClientError, toFieldErrorMap } from '../api/client';
import type { RegisterRole } from '../api/types';
import { useAuth } from '../auth/useAuth';
import { AlertBanner } from '../components/AlertBanner';
import { getPasswordChecks, validateRegister } from '../utils/validation';

export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [role, setRole] = useState<RegisterRole>('TENANT');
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
  const checks = getPasswordChecks(password);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setServerError(null);
    setServerFieldErrors({});

    const errors = validateRegister({ name, email, password, role });
    setClientErrors(errors);
    if (Object.keys(errors).length > 0) return;

    setIsSubmitting(true);
    try {
      const user = await register({
        name: name.trim(),
        email: email.trim(),
        password,
        role,
      });
      navigate(user.role === 'OWNER' ? '/owner/properties' : '/account', {
        replace: true,
      });
    } catch (err) {
      if (err instanceof ApiClientError) {
        setServerFieldErrors(toFieldErrorMap(err));
        setServerError({ code: err.code, message: err.message });
      } else {
        setServerError({
          message: 'Unable to create account right now. Please try again.',
        });
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  return (
    <div className="container auth-shell">
      <section className="card auth-card" aria-labelledby="register-heading">
        <p className="eyebrow">Get started</p>
        <h1 id="register-heading">Create your account</h1>
        <p className="muted">
          Choose Tenant to browse rental homes or Owner to list and manage your
          properties.
        </p>

        {serverError && (
          <AlertBanner
            tone="error"
            title="Could not create account"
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
          <fieldset className="field role-fieldset">
            <legend>Account role</legend>
            <div className="role-picker">
              <button
                type="button"
                className={
                  role === 'TENANT'
                    ? 'role-option role-option--selected'
                    : 'role-option'
                }
                aria-pressed={role === 'TENANT'}
                disabled={isSubmitting}
                onClick={() => setRole('TENANT')}
              >
                <strong>Tenant</strong>
                <span className="muted small">Browse verified homes</span>
              </button>
              <button
                type="button"
                className={
                  role === 'OWNER'
                    ? 'role-option role-option--selected'
                    : 'role-option'
                }
                aria-pressed={role === 'OWNER'}
                disabled={isSubmitting}
                onClick={() => setRole('OWNER')}
              >
                <strong>Owner</strong>
                <span className="muted small">List &amp; manage properties</span>
              </button>
            </div>
            {mergedErrors.role && (
              <p className="field__error">{mergedErrors.role}</p>
            )}
          </fieldset>

          <div className="field">
            <label htmlFor="reg-name">Full name</label>
            <input
              id="reg-name"
              name="name"
              type="text"
              autoComplete="name"
              maxLength={100}
              value={name}
              onChange={(e) => {
                setName(e.target.value);
                setClientErrors((prev) => ({ ...prev, name: '' }));
              }}
              disabled={isSubmitting}
              aria-invalid={Boolean(mergedErrors.name)}
              aria-describedby={mergedErrors.name ? 'reg-name-err' : undefined}
            />
            {mergedErrors.name && (
              <p id="reg-name-err" className="field__error">
                {mergedErrors.name}
              </p>
            )}
          </div>

          <div className="field">
            <label htmlFor="reg-email">Email address</label>
            <input
              id="reg-email"
              name="email"
              type="email"
              autoComplete="email"
              maxLength={255}
              value={email}
              onChange={(e) => {
                setEmail(e.target.value);
                setClientErrors((prev) => ({ ...prev, email: '' }));
              }}
              disabled={isSubmitting}
              aria-invalid={Boolean(mergedErrors.email)}
              aria-describedby={mergedErrors.email ? 'reg-email-err' : undefined}
            />
            {mergedErrors.email && (
              <p id="reg-email-err" className="field__error">
                {mergedErrors.email}
              </p>
            )}
          </div>

          <div className="field">
            <label htmlFor="reg-password">Password</label>
            <input
              id="reg-password"
              name="password"
              type="password"
              autoComplete="new-password"
              value={password}
              onChange={(e) => {
                setPassword(e.target.value);
                setClientErrors((prev) => ({ ...prev, password: '' }));
              }}
              disabled={isSubmitting}
              aria-invalid={Boolean(mergedErrors.password)}
              aria-describedby="reg-password-rules"
            />
            <ul id="reg-password-rules" className="password-rules">
              <li className={checks.length ? 'rule-ok' : ''}>
                8–72 characters
              </li>
              <li className={checks.uppercase ? 'rule-ok' : ''}>
                One uppercase letter
              </li>
              <li className={checks.lowercase ? 'rule-ok' : ''}>
                One lowercase letter
              </li>
              <li className={checks.digit ? 'rule-ok' : ''}>One digit</li>
            </ul>
            {mergedErrors.password && (
              <p className="field__error">{mergedErrors.password}</p>
            )}
          </div>

          <button
            type="submit"
            className="btn btn--primary btn--full"
            disabled={isSubmitting}
          >
            {isSubmitting ? 'Creating account…' : 'Create account'}
          </button>
        </form>

        <p className="auth-card__footer muted small">
          Already have an account? <Link to="/login">Log in</Link>
        </p>
      </section>
    </div>
  );
}
