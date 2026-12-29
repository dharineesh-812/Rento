import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiClientError } from '../api/client';
import {
  archiveProperty,
  listProperties,
  submitProperty,
} from '../api/properties';
import type { PageResponse, PropertyResponse } from '../api/types';
import { AlertBanner } from '../components/AlertBanner';
import { Pagination } from '../components/Pagination';
import { PropertyCard } from '../components/PropertyCard';

const PAGE_SIZE = 12;

export function OwnerPropertiesPage() {
  const [page, setPage] = useState(0);
  const [data, setData] = useState<PageResponse<PropertyResponse> | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<ApiClientError | null>(null);
  const [actionError, setActionError] = useState<ApiClientError | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);
  const [confirmArchiveId, setConfirmArchiveId] = useState<number | null>(null);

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
                  message: 'Could not load your listings.',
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
  }, [page]);

  function replaceItem(updated: PropertyResponse) {
    setData((prev) =>
      prev
        ? {
            ...prev,
            items: prev.items.map((item) =>
              item.id === updated.id ? updated : item,
            ),
          }
        : prev,
    );
  }

  async function handleSubmitReview(id: number) {
    setBusyId(id);
    setActionError(null);
    setFeedback(null);
    try {
      const updated = await submitProperty(id);
      replaceItem(updated);
      setFeedback(`"${updated.title}" submitted for admin review.`);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setActionError(err);
      } else {
        setActionError(
          new ApiClientError(
            {
              code: 'UNKNOWN_ERROR',
              message: 'Failed to submit listing.',
              fieldErrors: [],
            },
            0,
          ),
        );
      }
    } finally {
      setBusyId(null);
    }
  }

  async function handleArchive(id: number) {
    setBusyId(id);
    setActionError(null);
    setFeedback(null);
    try {
      const updated = await archiveProperty(id);
      replaceItem(updated);
      setConfirmArchiveId(null);
      setFeedback(`"${updated.title}" moved to ARCHIVED.`);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setActionError(err);
      } else {
        setActionError(
          new ApiClientError(
            {
              code: 'UNKNOWN_ERROR',
              message: 'Failed to archive listing.',
              fieldErrors: [],
            },
            0,
          ),
        );
      }
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div className="container page-stack">
      <div className="section__row">
        <div>
          <p className="eyebrow">Owner workspace</p>
          <h1>My listings</h1>
          <p className="muted">
            Create drafts, upload up to 8 photos, submit for review, and track
            listing status.
          </p>
        </div>

        <Link to="/owner/properties/new" className="btn btn--primary">
          + New listing
        </Link>
      </div>

      {actionError && (
        <AlertBanner
          tone="error"
          title="Could not update listing"
          code={actionError.code}
        >
          {actionError.message}
        </AlertBanner>
      )}
      {feedback && <AlertBanner tone="success">{feedback}</AlertBanner>}

      {isLoading && (
        <div className="card state-card" role="status" aria-live="polite">
          <p className="muted">Loading your listings&hellip;</p>
        </div>
      )}

      {!isLoading && error && (
        <AlertBanner
          tone="error"
          title="Could not load listings"
          code={error.code}
        >
          {error.message}
        </AlertBanner>
      )}

      {!isLoading && !error && data && data.items.length === 0 && (
        <div className="card empty-state">
          <h2>No listings yet</h2>
          <p className="muted">
            Start by adding a draft property with rent, deposit, and address
            details in INR.
          </p>
          <Link to="/owner/properties/new" className="btn btn--primary">
            Create listing
          </Link>
        </div>
      )}

      {!isLoading && !error && data && data.items.length > 0 && (
        <>
          <div className="property-grid">
            {data.items.map((property) => {
              const isBusy = busyId === property.id;
              const canSubmit =
                property.status === 'DRAFT' || property.status === 'REJECTED';
              const isArchived = property.status === 'ARCHIVED';
              const isConfirming = confirmArchiveId === property.id;

              return (
                <PropertyCard
                  key={property.id}
                  property={property}
                  showStatus
                  actions={
                    <div className="inline-actions">
                      <Link
                        to={`/owner/properties/${property.id}/edit`}
                        className="btn btn--secondary btn--sm"
                      >
                        {isArchived ? 'View' : 'Edit & photos'}
                      </Link>

                      {canSubmit && (
                        <button
                          type="button"
                          className="btn btn--primary btn--sm"
                          disabled={isBusy}
                          onClick={() => void handleSubmitReview(property.id)}
                        >
                          {isBusy ? 'Submitting…' : 'Submit'}
                        </button>
                      )}

                      {!isArchived && !isConfirming && (
                        <button
                          type="button"
                          className="btn btn--danger btn--sm"
                          disabled={isBusy}
                          onClick={() => setConfirmArchiveId(property.id)}
                        >
                          Archive
                        </button>
                      )}

                      {isConfirming && (
                        <div className="inline-confirm">
                          <button
                            type="button"
                            className="btn btn--danger btn--sm"
                            disabled={isBusy}
                            onClick={() => void handleArchive(property.id)}
                          >
                            {isBusy ? 'Archiving…' : 'Confirm'}
                          </button>
                          <button
                            type="button"
                            className="btn btn--secondary btn--sm"
                            disabled={isBusy}
                            onClick={() => setConfirmArchiveId(null)}
                          >
                            Cancel
                          </button>
                        </div>
                      )}
                    </div>
                  }
                />
              );
            })}
          </div>

          <Pagination
            page={data.page}
            totalPages={data.totalPages}
            totalElements={data.totalElements}
            onPageChange={(next) => {
              setIsLoading(true);
              setError(null);
              setPage(next);
            }}
          />
        </>
      )}
    </div>
  );
}
