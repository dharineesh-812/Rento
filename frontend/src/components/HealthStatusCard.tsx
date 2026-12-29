import { HEALTH_ENDPOINT } from '../config/env';
import type { HealthState } from '../hooks/useHealthCheck';

interface HealthStatusCardProps {
  state: HealthState;
  onRecheck: () => void;
  expanded?: boolean;
}

const BADGE_COPY: Record<
  HealthState['phase'],
  { label: string; className: string }
> = {
  loading: { label: 'Checking', className: 'status-badge status-badge--loading' },
  healthy: { label: 'Connected', className: 'status-badge status-badge--up' },
  degraded: {
    label: 'Degraded',
    className: 'status-badge status-badge--degraded',
  },
  error: {
    label: 'Backend offline',
    className: 'status-badge status-badge--error',
  },
};

export function HealthStatusCard({
  state,
  onRecheck,
  expanded = false,
}: HealthStatusCardProps) {
  const badge = BADGE_COPY[state.phase];

  return (
    <section
      className={expanded ? 'card status-card status-card--expanded' : 'card status-card'}
      aria-labelledby="api-health-heading"
    >
      <div className="status-card__header">
        <div>
          <p className="eyebrow">Backend API health</p>
          <h2 id="api-health-heading" className="status-card__title">
            GET <code>{HEALTH_ENDPOINT}</code>
          </h2>
        </div>

        <span className={badge.className} role="status" aria-live="polite">
          <span className="status-dot" aria-hidden="true" />
          {badge.label}
        </span>
      </div>

      <div className="status-card__body" aria-live="polite">
        {state.phase === 'loading' && (
          <p className="muted">
            Checking backend availability at <code>{HEALTH_ENDPOINT}</code>&hellip;
          </p>
        )}

        {(state.phase === 'healthy' || state.phase === 'degraded') && (
          <dl className="meta-grid">
            <div className="meta-item">
              <dt>Reported status</dt>
              <dd>{state.result.status}</dd>
            </div>
            <div className="meta-item">
              <dt>HTTP status</dt>
              <dd>{state.result.httpStatus}</dd>
            </div>
            <div className="meta-item">
              <dt>Response time</dt>
              <dd>{state.result.latencyMs} ms</dd>
            </div>
            <div className="meta-item">
              <dt>Checked (UTC)</dt>
              <dd>
                <code>{state.result.checkedAtUtc}</code>
              </dd>
            </div>
          </dl>
        )}

        {state.phase === 'error' && (
          <div className="error-envelope" role="alert">
            <div className="error-envelope__row">
              <span className="error-envelope__label">Code</span>
              <code>{state.error.code}</code>
            </div>
            <div className="error-envelope__row">
              <span className="error-envelope__label">Message</span>
              <span>{state.error.message}</span>
            </div>
            <div className="error-envelope__row">
              <span className="error-envelope__label">Field errors</span>
              <span>
                {state.error.fieldErrors.length === 0
                  ? 'None'
                  : state.error.fieldErrors
                      .map((fe) => `${fe.field}: ${fe.message}`)
                      .join(', ')}
              </span>
            </div>
            {expanded && (
              <div className="error-envelope__row">
                <span className="error-envelope__label">Checked (UTC)</span>
                <code>{state.checkedAtUtc}</code>
              </div>
            )}
          </div>
        )}
      </div>

      <div className="status-card__footer">
        <button
          type="button"
          className="btn btn--secondary"
          onClick={onRecheck}
          disabled={state.phase === 'loading'}
        >
          {state.phase === 'loading' ? 'Checking…' : 'Recheck API'}
        </button>

        {state.phase === 'error' && (
          <p className="status-card__hint">
            Expected on the backend branch (default proxy target:{' '}
            <code>http://localhost:8080</code>).
          </p>
        )}
      </div>
    </section>
  );
}
