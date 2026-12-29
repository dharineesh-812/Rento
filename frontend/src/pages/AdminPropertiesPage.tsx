import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiClientError } from '../api/client';
import { decideProperty, listProperties } from '../api/properties';
import {
  PROPERTY_STATUSES,
  type PageResponse,
  type PropertyDecision,
  type PropertyResponse,
  type PropertyStatus,
} from '../api/types';
import { AlertBanner } from '../components/AlertBanner';
import { Pagination } from '../components/Pagination';
import { PropertyStatusBadge } from '../components/StatusBadge';
import {
  formatBedrooms,
  formatInr,
  formatPropertyStatus,
  formatPropertyType,
  formatUtcTimestamp,
} from '../utils/format';

const PAGE_SIZE = 20;

export function AdminPropertiesPage() {
  const [page, setPage] = useState(0);
  const [statusView, setStatusView] = useState<'ALL' | PropertyStatus>('PENDING');
  const [data, setData] = useState<PageResponse<PropertyResponse> | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<ApiClientError | null>(null);
  const [actionError, setActionError] = useState<ApiClientError | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);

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
                  message: 'Could not load listings for review.',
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

  async function handleDecision(id: number, decision: PropertyDecision) {
    setBusyId(id);
    setActionError(null);
    setFeedback(null);
    try {
      const updated = await decideProperty(id, decision);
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
      setFeedback(
        decision === 'APPROVE'
          ? `"${updated.title}" approved and published.`
          : `"${updated.title}" rejected.`,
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
      setBusyId(null);
    }
  }

  const visibleItems =
    data?.items.filter((item) =>
      statusView === 'ALL' ? true : item.status === statusView,
    ) ?? [];

  return (
    <div className="container page-stack">
      <div className="section__header">
        <p className="eyebrow">Admin review</p>
        <h1>Listing review queue</h1>
        <p className="muted">
          Approve or reject <code>PENDING</code> listings. View tabs filter the
          currently loaded page (server-side filters arrive in Phase 3).
        </p>
      </div>

      <div className="filter-tabs" role="tablist" aria-label="Filter loaded page by status">
        <button
          type="button"
          role="tab"
          aria-selected={statusView === 'ALL'}
          className={
            statusView === 'ALL' ? 'tab-btn tab-btn--active' : 'tab-btn'
          }
          onClick={() => setStatusView('ALL')}
        >
          All on page ({data?.items.length ?? 0})
        </button>
        {PROPERTY_STATUSES.map((status) => {
          const count =
            data?.items.filter((i) => i.status === status).length ?? 0;
          return (
            <button
              key={status}
              type="button"
              role="tab"
              aria-selected={statusView === status}
              className={
                statusView === status ? 'tab-btn tab-btn--active' : 'tab-btn'
              }
              onClick={() => setStatusView(status)}
            >
              {formatPropertyStatus(status)} ({count})
            </button>
          );
        })}
      </div>

      {actionError && (
        <AlertBanner
          tone="error"
          title="Decision failed"
          code={actionError.code}
        >
          {actionError.message}
        </AlertBanner>
      )}
      {feedback && <AlertBanner tone="success">{feedback}</AlertBanner>}

      {isLoading && (
        <div className="card state-card" role="status" aria-live="polite">
          <p className="muted">Loading listings&hellip;</p>
        </div>
      )}

      {!isLoading && error && (
        <AlertBanner
          tone="error"
          title="Could not load review queue"
          code={error.code}
        >
          {error.message}
        </AlertBanner>
      )}

      {!isLoading && !error && data && visibleItems.length === 0 && (
        <div className="card empty-state">
          <h2>No {statusView === 'ALL' ? '' : statusView.toLowerCase()} listings on this page</h2>
          <p className="muted">
            Switch tabs above or move to another page to inspect more listings.
          </p>
        </div>
      )}

      {!isLoading && !error && data && visibleItems.length > 0 && (
        <>
          <div className="review-list">
            {visibleItems.map((property) => {
              const isBusy = busyId === property.id;
              return (
                <article key={property.id} className="card review-row">
                  <div className="review-row__info">
                    <div className="review-row__top">
                      <span className="eyebrow">
                        #{property.id} &middot; {property.city}
                      </span>
                      <PropertyStatusBadge status={property.status} />
                    </div>
                    <h3>
                      <Link to={`/properties/${property.id}`}>
                        {property.title}
                      </Link>
                    </h3>
                    <p className="muted small">
                      {formatPropertyType(property.type)} &middot;{' '}
                      {formatBedrooms(property.bedrooms)} &middot;{' '}
                      {formatInr(property.monthlyRent)} / mo &middot;{' '}
                      {property.images.length} photos &middot; Owner #
                      {property.ownerId} &middot; Updated{' '}
                      {formatUtcTimestamp(property.updatedAt)}
                    </p>
                  </div>

                  <div className="inline-actions">
                    <Link
                      to={`/properties/${property.id}`}
                      className="btn btn--secondary btn--sm"
                    >
                      Inspect
                    </Link>

                    {property.status === 'PENDING' && (
                      <>
                        <button
                          type="button"
                          className="btn btn--primary btn--sm"
                          disabled={isBusy}
                          onClick={() =>
                            void handleDecision(property.id, 'APPROVE')
                          }
                        >
                          {isBusy ? 'Saving…' : 'Approve'}
                        </button>
                        <button
                          type="button"
                          className="btn btn--danger btn--sm"
                          disabled={isBusy}
                          onClick={() =>
                            void handleDecision(property.id, 'REJECT')
                          }
                        >
                          Reject
                        </button>
                      </>
                    )}
                  </div>
                </article>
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
