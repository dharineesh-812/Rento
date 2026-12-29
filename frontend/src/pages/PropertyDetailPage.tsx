import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ApiClientError } from '../api/client';
import { decideProperty, getPropertyById } from '../api/properties';
import type { PropertyDecision, PropertyResponse } from '../api/types';
import { useAuth } from '../auth/useAuth';
import { AlertBanner } from '../components/AlertBanner';
import { PropertyStatusBadge } from '../components/StatusBadge';
import { resolveAssetUrl } from '../config/env';
import {
  formatBedrooms,
  formatInr,
  formatPropertyType,
  formatUtcTimestamp,
} from '../utils/format';

export function PropertyDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();
  const numericId = Number(id);
  const isValidId = Number.isInteger(numericId) && numericId > 0;

  const [property, setProperty] = useState<PropertyResponse | null>(null);
  const [selectedIndex, setSelectedIndex] = useState(0);
  const [isLoading, setIsLoading] = useState(isValidId);
  const [error, setError] = useState<ApiClientError | null>(null);
  const [actionError, setActionError] = useState<ApiClientError | null>(null);
  const [actionMessage, setActionMessage] = useState<string | null>(null);
  const [isDeciding, setIsDeciding] = useState(false);

  useEffect(() => {
    if (!isValidId) return;
    const controller = new AbortController();

    async function load() {
      try {
        const result = await getPropertyById(numericId, controller.signal);
        if (!controller.signal.aborted) {
          setProperty(result);
          setSelectedIndex(0);
          setError(null);
        }
      } catch (err) {
        if (
          controller.signal.aborted ||
          (err instanceof DOMException && err.name === 'AbortError')
        ) {
          return;
        }
        setProperty(null);
        setError(
          err instanceof ApiClientError
            ? err
            : new ApiClientError(
                {
                  code: 'UNKNOWN_ERROR',
                  message: 'Could not load property details.',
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
  }, [numericId, isValidId]);

  async function handleAdminDecision(decision: PropertyDecision) {
    if (!property || isDeciding) return;
    setIsDeciding(true);
    setActionError(null);
    setActionMessage(null);

    try {
      const updated = await decideProperty(property.id, decision);
      setProperty(updated);
      setActionMessage(
        decision === 'APPROVE'
          ? 'Listing approved and published.'
          : 'Listing rejected.',
      );
    } catch (err) {
      if (err instanceof ApiClientError) {
        setActionError(err);
      } else {
        setActionError(
          new ApiClientError(
            {
              code: 'UNKNOWN_ERROR',
              message: 'Failed to submit decision.',
              fieldErrors: [],
            },
            0,
          ),
        );
      }
    } finally {
      setIsDeciding(false);
    }
  }

  if (!isValidId) {
    return (
      <div className="container page-stack">
        <section className="card state-card" role="alert">
          <p className="eyebrow">404</p>
          <h1>Invalid listing ID</h1>
          <p className="muted">The requested listing link is not valid.</p>
          <Link to="/" className="btn btn--primary">
            Back to listings
          </Link>
        </section>
      </div>
    );
  }

  if (isLoading) {
    return (
      <div className="container page-stack">
        <div className="card state-card" role="status" aria-live="polite">
          <p className="muted">Loading listing details&hellip;</p>
        </div>
      </div>
    );
  }

  if (error || !property) {
    return (
      <div className="container page-stack">
        <section className="card state-card" role="alert">
          <p className="eyebrow">
            {error?.status === 404 ? '404 · Not found' : error?.code ?? 'Error'}
          </p>
          <h1>
            {error?.status === 404
              ? 'Listing not found'
              : 'Could not load listing'}
          </h1>
          <p className="muted">
            {error?.status === 404
              ? 'This listing may have been removed or is not yet published for public viewing.'
              : error?.message ?? 'Unexpected error loading listing.'}
          </p>
          <Link to="/" className="btn btn--primary">
            Back to listings
          </Link>
        </section>
      </div>
    );
  }

  const isOwner = user?.role === 'OWNER' && user.id === property.ownerId;
  const isAdmin = user?.role === 'ADMIN';
  const showStatus = isOwner || isAdmin;
  const activeImage = property.images[selectedIndex] ?? property.images[0];

  return (
    <div className="container page-stack">
      <div className="breadcrumb-row">
        <Link to="/" className="back-link">
          &larr; Back to listings
        </Link>

        {isOwner && (
          <Link
            to={`/owner/properties/${property.id}/edit`}
            className="btn btn--secondary btn--sm"
          >
            Edit &amp; manage listing
          </Link>
        )}
      </div>

      {actionError && (
        <AlertBanner
          tone="error"
          title="Action failed"
          code={actionError.code}
        >
          {actionError.message}
        </AlertBanner>
      )}
      {actionMessage && <AlertBanner tone="success">{actionMessage}</AlertBanner>}

      <div className="detail-layout">
        <section className="detail-gallery" aria-label="Property photos">
          <div className="card detail-gallery__stage">
            {activeImage ? (
              <img
                src={resolveAssetUrl(activeImage.url)}
                alt={`${property.title} photo ${activeImage.position + 1}`}
                className="detail-gallery__main-img"
              />
            ) : (
              <div className="detail-gallery__empty">
                <p className="muted">No photos uploaded for this listing.</p>
              </div>
            )}
          </div>

          {property.images.length > 1 && (
            <div className="detail-thumbs" role="list">
              {property.images.map((img, idx) => (
                <button
                  key={img.id}
                  type="button"
                  className={
                    idx === selectedIndex
                      ? 'detail-thumb detail-thumb--active'
                      : 'detail-thumb'
                  }
                  onClick={() => setSelectedIndex(idx)}
                  aria-label={`Show photo ${idx + 1}`}
                  aria-pressed={idx === selectedIndex}
                >
                  <img
                    src={resolveAssetUrl(img.url)}
                    alt={`Thumbnail ${idx + 1}`}
                  />
                </button>
              ))}
            </div>
          )}
        </section>

        <aside className="detail-sidebar">
          <div className="card detail-summary">
            <div className="detail-summary__top">
              <span className="eyebrow">{property.city}</span>
              {showStatus && <PropertyStatusBadge status={property.status} />}
            </div>

            <h1>{property.title}</h1>
            <p className="muted">{property.address}</p>

            <div className="detail-pricing">
              <div>
                <p className="muted small">Monthly rent</p>
                <p className="detail-pricing__amount">
                  {formatInr(property.monthlyRent)}
                </p>
              </div>
              <div>
                <p className="muted small">Security deposit</p>
                <p className="detail-pricing__deposit">
                  {formatInr(property.deposit)}
                </p>
              </div>
            </div>

            <dl className="detail-specs">
              <div>
                <dt>Property type</dt>
                <dd>{formatPropertyType(property.type)}</dd>
              </div>
              <div>
                <dt>Bedrooms</dt>
                <dd>{formatBedrooms(property.bedrooms)}</dd>
              </div>
              <div>
                <dt>Photos</dt>
                <dd>{property.images.length} / 8</dd>
              </div>
              <div>
                <dt>Updated (UTC)</dt>
                <dd>{formatUtcTimestamp(property.updatedAt)}</dd>
              </div>
            </dl>

            {isAdmin && property.status === 'PENDING' && (
              <div className="detail-admin-actions">
                <p className="eyebrow">Admin review</p>
                <div className="inline-actions">
                  <button
                    type="button"
                    className="btn btn--primary"
                    disabled={isDeciding}
                    onClick={() => void handleAdminDecision('APPROVE')}
                  >
                    {isDeciding ? 'Saving…' : 'Approve listing'}
                  </button>
                  <button
                    type="button"
                    className="btn btn--danger"
                    disabled={isDeciding}
                    onClick={() => void handleAdminDecision('REJECT')}
                  >
                    Reject
                  </button>
                </div>
              </div>
            )}
          </div>
        </aside>
      </div>

      <section className="card detail-description" aria-labelledby="desc-heading">
        <p className="eyebrow">Overview</p>
        <h2 id="desc-heading">About this home</h2>
        <p className="detail-description__text">{property.description}</p>
        <p className="muted small">
          Listed {formatUtcTimestamp(property.createdAt)}
        </p>
      </section>
    </div>
  );
}
