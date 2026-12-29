import { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/useAuth';

function BrandMark() {
  return (
    <svg
      className="brand__mark"
      viewBox="0 0 32 32"
      fill="none"
      aria-hidden="true"
    >
      <rect width="32" height="32" rx="8" fill="currentColor" />
      <path
        d="M7 15.5L16 8l9 7.5V24a1 1 0 0 1-1 1h-5.2v-5.5a1 1 0 0 0-1-1h-3.6a1 1 0 0 0-1 1V25H8a1 1 0 0 1-1-1v-8.5Z"
        stroke="#FAF8F5"
        strokeWidth="2"
        strokeLinejoin="round"
      />
    </svg>
  );
}

export function Layout() {
  const { user, isLoading, logout } = useAuth();
  const navigate = useNavigate();
  const [menuOpen, setMenuOpen] = useState(false);
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  const navClass = ({ isActive }: { isActive: boolean }) =>
    isActive ? 'nav-link nav-link--active' : 'nav-link';

  async function handleLogout() {
    setIsLoggingOut(true);
    try {
      await logout();
      setMenuOpen(false);
      navigate('/', { replace: true });
    } finally {
      setIsLoggingOut(false);
    }
  }

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">
        Skip to content
      </a>

      <header className="site-header">
        <div className="container site-header__inner">
          <NavLink
            to="/"
            className="brand"
            end
            onClick={() => setMenuOpen(false)}
          >
            <BrandMark />
            <span className="brand__name">Rento</span>
          </NavLink>

          <button
            type="button"
            className="nav-toggle"
            aria-expanded={menuOpen}
            aria-controls="primary-nav"
            aria-label="Toggle navigation menu"
            onClick={() => setMenuOpen((prev) => !prev)}
          >
            {menuOpen ? 'Close' : 'Menu'}
          </button>

          <nav
            id="primary-nav"
            className={menuOpen ? 'site-nav site-nav--open' : 'site-nav'}
            aria-label="Primary navigation"
          >
            <div className="site-nav__group">
              <NavLink
                to="/"
                end
                className={navClass}
                onClick={() => setMenuOpen(false)}
              >
                Listings
              </NavLink>

              {user?.role === 'OWNER' && (
                <NavLink
                  to="/owner/properties"
                  className={navClass}
                  onClick={() => setMenuOpen(false)}
                >
                  My Listings
                </NavLink>
              )}

              {user?.role === 'ADMIN' && (
                <NavLink
                  to="/admin/properties"
                  className={navClass}
                  onClick={() => setMenuOpen(false)}
                >
                  Review Queue
                </NavLink>
              )}

              <NavLink
                to="/status"
                className={navClass}
                onClick={() => setMenuOpen(false)}
              >
                Status
              </NavLink>
            </div>

            <div className="site-nav__group site-nav__auth">
              {isLoading ? (
                <span className="muted small">Session&hellip;</span>
              ) : user ? (
                <>
                  <NavLink
                    to="/account"
                    className={navClass}
                    onClick={() => setMenuOpen(false)}
                  >
                    {user.name}
                  </NavLink>
                  <button
                    type="button"
                    className="btn btn--secondary btn--sm"
                    onClick={() => void handleLogout()}
                    disabled={isLoggingOut}
                  >
                    {isLoggingOut ? 'Signing out…' : 'Sign out'}
                  </button>
                </>
              ) : (
                <>
                  <NavLink
                    to="/login"
                    className={navClass}
                    onClick={() => setMenuOpen(false)}
                  >
                    Log in
                  </NavLink>
                  <NavLink
                    to="/register"
                    className="btn btn--primary btn--sm"
                    onClick={() => setMenuOpen(false)}
                  >
                    Create account
                  </NavLink>
                </>
              )}
            </div>
          </nav>
        </div>
      </header>

      <main id="main-content" className="site-main" tabIndex={-1}>
        <Outlet />
      </main>

      <footer className="site-footer">
        <div className="container site-footer__inner">
          <p className="muted">
            Rento &middot; Rental homes platform.
          </p>
          <p className="muted">Amounts in INR &middot; Timestamps in UTC</p>
        </div>
      </footer>
    </div>
  );
}
