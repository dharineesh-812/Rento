import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return (
    <div className="container page-stack">
      <section className="card not-found-card" aria-labelledby="not-found-title">
        <p className="eyebrow">404</p>
        <h1 id="not-found-title">Page not found</h1>
        <p className="muted">
          This route isn&rsquo;t part of Phase 0 yet. Head back to the overview
          or inspect the system status page.
        </p>
        <div className="hero__actions">
          <Link to="/" className="btn btn--primary">
            Back to overview
          </Link>
          <Link to="/status" className="btn btn--secondary">
            System status
          </Link>
        </div>
      </section>
    </div>
  );
}
