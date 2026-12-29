import { Link, Navigate, useLocation } from 'react-router-dom';
import type { ReactNode } from 'react';
import type { UserRole } from '../api/types';
import { useAuth } from '../auth/useAuth';

interface ProtectedRouteProps {
  allowedRoles?: readonly UserRole[];
  children: ReactNode;
}

export function ProtectedRoute({
  allowedRoles,
  children,
}: ProtectedRouteProps) {
  const { user, isLoading } = useAuth();
  const location = useLocation();

  if (isLoading) {
    return (
      <div className="container page-stack">
        <div className="card state-card" role="status" aria-live="polite">
          <p className="muted">Checking your session&hellip;</p>
        </div>
      </div>
    );
  }

  if (!user) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    return (
      <div className="container page-stack">
        <section className="card state-card" role="alert">
          <p className="eyebrow">403 &middot; Forbidden</p>
          <h1>Access denied</h1>
          <p className="muted">
            Your account role (<strong>{user.role}</strong>) does not have
            permission to view this page.
          </p>
          <div className="hero__actions">
            <Link to="/" className="btn btn--primary">
              Back to listings
            </Link>
            <Link to="/account" className="btn btn--secondary">
              View account
            </Link>
          </div>
        </section>
      </div>
    );
  }

  return <>{children}</>;
}
