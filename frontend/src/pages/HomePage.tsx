import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiClientError } from '../api/client';
import { listProperties } from '../api/properties';
import type { PageResponse, PropertyResponse } from '../api/types';
import { useAuth } from '../auth/useAuth';
import { AlertBanner } from '../components/AlertBanner';
import { Pagination } from '../components/Pagination';
import { PropertyCard } from '../components/PropertyCard';

const PAGE_SIZE = 12;

export function HomePage() {
  const { user } = useAuth();
  const [page, setPage] = useState(0);
  const [reloadToken, setReloadToken] = useState(0);
  const [data, setData] = useState<PageResponse<PropertyResponse> | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<ApiClientError | null>(null);

  useEffect(() => {
    const controller = new AbortController();

    async function load() {
      try {
        const result = await listProperties(
          { page, size: PAGE_SIZE },
          controller.signal,
        );
        if (!controller.signal.aborted) {
          setData(result);
          setError(null);
        }
      } catch (err) {
        if (
          controller.signal.aborted ||
          (err instanceof DOMException && err.name === 'AbortError')
        ) {
          return;
        }
        setData(null);
        setError(
          err instanceof ApiClientError
            ? err
            : new ApiClientError(
                {
                  code: 'UNKNOWN_ERROR',
                  message: 'Could not load listings.',
                  fieldErrors: [],
                },
                0,
              ),
        );
      } finally {
        if (!controller.signal.aborted) {
          setIsLoading(false);
        }
      }
    }

    void load();
    return () => {
      controller.abort();
    };
  }, [page, reloadToken]);

  function handlePageChange(nextPage: number) {
    setIsLoading(true);
    setError(null);
    setPage(nextPage);
  }

  function handleRetry() {
    setIsLoading(true);
    setError(null);
    setReloadToken((n) => n + 1);
  }

  const isOwner = user?.role === 'OWNER';
  const isAdmin = user?.role === 'ADMIN';

  return (
    <div className="container page-stack">
      <section className="hero-banner">
        <div className="hero-banner__copy">
          <p className="eyebrow">Rento &middot; Verified Rental Homes</p>
          <h1>Find a home you can trust.</h1>
          <p className="hero__lead">
            Owners publish reviewed listings directly, and tenants browse clear
            INR pricing, verified photos, and full property details.
          </p>
        </div>

        <div className="hero-banner__actions">
          {!user && (
            <>
              <Link to="/register" className="btn btn--primary">
                Create account
              </Link>
              <Link to="/login" className="btn btn--secondary">
                Log in
              </Link>
            </>
          )}
          {isOwner && (
            <>
              <Link to="/owner/properties/new" className="btn btn--primary">
                New listing
              </Link>
              <Link to="/owner/properties" className="btn btn--secondary">
                Manage my listings
              </Link>
            </>
          )}
          {isAdmin && (
            <Link to="/admin/properties" className="btn btn--primary">
              Open review queue
            </Link>
          )}
          {user?.role === 'TENANT' && (
            <Link to="/account" className="btn btn--secondary">
              View account
            </Link>
          )}
        </div>
      </section>

      {(isOwner || isAdmin) && (
        <AlertBanner tone="info">
          {isOwner
            ? 'Because you are signed in as an Owner, GET /api/v1/properties returns your own listings (all statuses). Use My Listings for editing, photo uploads, and submissions.'
            : 'Because you are signed in as an Admin, GET /api/v1/properties returns all listings across owners. Use Review Queue to approve or reject PENDING listings.'}
        </AlertBanner>
      )}

      <section aria-labelledby="listings-heading" className="section">
        <div className="section__row">
          <div>
            <p className="eyebrow">
              {isOwner
                ? 'Your listings'
                : isAdmin
                  ? 'All listings'
                  : 'Published listings'}
            </p>
            <h2 id="listings-heading">
              {isOwner
                ? 'Owner portfolio'
                : isAdmin
                  ? 'Platform inventory'
                  : 'Available homes'}
            </h2>
          </div>

          {data && (
            <p className="muted small">
              {data.totalElements}{' '}
              {data.totalElements === 1 ? 'listing' : 'listings'}
            </p>
          )}
        </div>

        {isLoading && (
          <div className="property-grid" role="status" aria-live="polite">
            <div className="card skeleton-card" />
            <div className="card skeleton-card" />
            <div className="card skeleton-card" />
          </div>
        )}

        {!isLoading && error && (
          <AlertBanner
            tone="error"
            title="Could not load listings"
            code={error.code}
          >
            <p>{error.message}</p>
            <div className="inline-actions">
              <button
                type="button"
                className="btn btn--secondary btn--sm"
                onClick={handleRetry}
              >
                Retry
              </button>
              <Link to="/status" className="btn btn--secondary btn--sm">
                System status
              </Link>
            </div>
          </AlertBanner>
        )}

        {!isLoading && !error && data && data.items.length === 0 && (
          <div className="card empty-state">
            <h3>No listings to display yet</h3>
            <p className="muted">
              {isOwner
                ? 'Create your first draft listing to add details, upload photos, and submit it for admin review.'
                : 'No published homes are available right now. Check back once an owner submits a listing and an admin approves it.'}
            </p>
            {isOwner && (
              <Link to="/owner/properties/new" className="btn btn--primary">
                Create your first listing
              </Link>
            )}
          </div>
        )}

        {!isLoading && !error && data && data.items.length > 0 && (
          <>
            <div className="property-grid">
              {data.items.map((property) => (
                <PropertyCard
                  key={property.id}
                  property={property}
                  showStatus={isOwner || isAdmin}
                />
              ))}
            </div>

            <Pagination
              page={data.page}
              totalPages={data.totalPages}
              totalElements={data.totalElements}
              onPageChange={handlePageChange}
            />
          </>
        )}
      </section>
    </div>
  );
}
