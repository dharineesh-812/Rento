import { HealthStatusCard } from '../components/HealthStatusCard';
import { API_BASE_URL, HEALTH_ENDPOINT } from '../config/env';
import { useHealthCheck } from '../hooks/useHealthCheck';

const SAMPLE_ERROR_SHAPE = `{
  "code": "ERROR_CODE",
  "message": "Human-readable description",
  "fieldErrors": {
    "email": "Email is already registered"
  }
}`;

const SAMPLE_PAGE_SHAPE = `{
  "items": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}`;

export function StatusPage() {
  const { state, recheck } = useHealthCheck();

  return (
    <div className="container page-stack">
      <section className="section">
        <div className="section__header">
          <p className="eyebrow">Diagnostics</p>
          <h1>System status</h1>
          <p className="muted">
            Live verification for the API health endpoint and contracts aligned
            with <code>origin/main</code> (Phases 0&ndash;2).
          </p>
        </div>

        <HealthStatusCard
          state={state}
          onRecheck={() => void recheck()}
          expanded
        />
      </section>

      <section aria-labelledby="contract-heading" className="section">
        <div className="section__header">
          <p className="eyebrow">Backend contract</p>
          <h2 id="contract-heading">API configuration</h2>
        </div>

        <div className="status-details-grid">
          <dl className="card conventions-grid">
            <div className="meta-item">
              <dt>Configured API base</dt>
              <dd>
                <code>{API_BASE_URL}</code>
              </dd>
            </div>
            <div className="meta-item">
              <dt>Health endpoint</dt>
              <dd>
                <code>{HEALTH_ENDPOINT}</code>
              </dd>
            </div>
            <div className="meta-item">
              <dt>Auth cookie</dt>
              <dd>
                <code>rento_auth</code> (HttpOnly, SameSite=Lax)
              </dd>
            </div>
            <div className="meta-item">
              <dt>CSRF header</dt>
              <dd>
                <code>X-XSRF-TOKEN</code> on mutating requests
              </dd>
            </div>
            <div className="meta-item">
              <dt>OpenAPI docs</dt>
              <dd>
                <code>/api/v1/swagger-ui.html</code>
              </dd>
            </div>
            <div className="meta-item">
              <dt>Pagination field</dt>
              <dd>
                <code>items</code> (zero-indexed <code>page</code>)
              </dd>
            </div>
          </dl>

          <div className="code-stack">
            <div className="card code-card">
              <p className="eyebrow">Error envelope (ApiError)</p>
              <pre>
                <code>{SAMPLE_ERROR_SHAPE}</code>
              </pre>
            </div>

            <div className="card code-card">
              <p className="eyebrow">Pagination envelope (PageResponse)</p>
              <pre>
                <code>{SAMPLE_PAGE_SHAPE}</code>
              </pre>
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}
