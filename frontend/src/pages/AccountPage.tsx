import { Link, useNavigate } from 'react-router-dom';
import { useState } from 'react';
import { useAuth } from '../auth/useAuth';
import { RoleBadge, UserStatusBadge } from '../components/StatusBadge';
import { formatUtcTimestamp } from '../utils/format';

export function AccountPage() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  if (!user) return null;

  async function handleSignOut() {
    setIsLoggingOut(true);
    try {
      await logout();
      navigate('/', { replace: true });
    } finally {
      setIsLoggingOut(false);
    }
  }

  return (
    <div className="container page-stack">
      <section className="section">
        <div className="section__header">
          <p className="eyebrow">Account</p>
          <h1>{user.name}</h1>
          <p className="muted">Signed in with HttpOnly cookie authentication.</p>
        </div>

        <div className="card account-card">
          <div className="account-card__badges">
            <RoleBadge role={user.role} />
            <UserStatusBadge status={user.status} />
          </div>

          <dl className="conventions-grid">
            <div className="meta-item">
              <dt>Name</dt>
              <dd>{user.name}</dd>
            </div>
            <div className="meta-item">
              <dt>Email</dt>
              <dd>{user.email}</dd>
            </div>
            <div className="meta-item">
              <dt>Role</dt>
              <dd>{user.role}</dd>
            </div>
            <div className="meta-item">
              <dt>Member since (UTC)</dt>
              <dd>{formatUtcTimestamp(user.createdAt)}</dd>
            </div>
          </dl>

          <div className="account-card__actions">
            {user.role === 'OWNER' && (
              <Link to="/owner/properties" className="btn btn--primary">
                Manage my listings
              </Link>
            )}
            {user.role === 'ADMIN' && (
              <Link to="/admin/properties" className="btn btn--primary">
                Open review queue
              </Link>
            )}
            <Link to="/" className="btn btn--secondary">
              View listings
            </Link>
            <button
              type="button"
              className="btn btn--danger"
              disabled={isLoggingOut}
              onClick={() => void handleSignOut()}
            >
              {isLoggingOut ? 'Signing out…' : 'Sign out'}
            </button>
          </div>
        </div>
      </section>
    </div>
  );
}
