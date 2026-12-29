import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { ApiClientError, toFieldErrorMap } from '../api/client';
import {
  archiveProperty,
  createProperty,
  getPropertyById,
  submitProperty,
  updateProperty,
} from '../api/properties';
import type {
  PropertyImageResponse,
  PropertyRequest,
  PropertyResponse,
} from '../api/types';
import { useAuth } from '../auth/useAuth';
import { AlertBanner } from '../components/AlertBanner';
import { ImageUploader } from '../components/ImageUploader';
import { PropertyForm } from '../components/PropertyForm';
import { PropertyStatusBadge } from '../components/StatusBadge';

export function OwnerPropertyEditorPage() {
  const { id } = useParams<{ id: string }>();
  const isEditMode = Boolean(id);
  const numericId = Number(id);
  const isValidId = !isEditMode || (Number.isInteger(numericId) && numericId > 0);

  const { user } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const initialNotice =
    typeof location.state === 'object' &&
    location.state !== null &&
    'notice' in location.state &&
    typeof (location.state as { notice?: unknown }).notice === 'string'
      ? (location.state as { notice: string }).notice
      : null;

  const [property, setProperty] = useState<PropertyResponse | null>(null);
  const [isLoading, setIsLoading] = useState(isEditMode && isValidId);
  const [loadError, setLoadError] = useState<ApiClientError | null>(null);

  const [isSubmitting, setIsSubmitting] = useState(false);
  const [serverError, setServerError] = useState<{
    code?: string;
    message: string;
  } | null>(null);
  const [serverFieldErrors, setServerFieldErrors] = useState<
    Record<string, string>
  >({});
  const [notice, setNotice] = useState<string | null>(initialNotice);

  const [isLifecycleBusy, setIsLifecycleBusy] = useState(false);
  const [confirmArchive, setConfirmArchive] = useState(false);

  useEffect(() => {
    if (!isEditMode || !isValidId) return;
    const controller = new AbortController();

    async function load() {
      try {
        const result = await getPropertyById(numericId, controller.signal);
        if (!controller.signal.aborted) {
          setProperty(result);
          setLoadError(null);
        }
      } catch (err) {
        if (
          controller.signal.aborted ||
          (err instanceof DOMException && err.name === 'AbortError')
        ) {
          return;
        }
        setProperty(null);
        setLoadError(
          err instanceof ApiClientError
            ? err
            : new ApiClientError(
                {
                  code: 'UNKNOWN_ERROR',
                  message: 'Could not load listing.',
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
  }, [isEditMode, isValidId, numericId]);

  async function handleSave(payload: PropertyRequest) {
    setIsSubmitting(true);
    setServerError(null);
    setServerFieldErrors({});
    setNotice(null);

    try {
      if (!isEditMode) {
        const created = await createProperty(payload);
        navigate(`/owner/properties/${created.id}/edit`, {
          replace: true,
          state: {
            notice:
              'Draft created. Upload up to 8 JPEG/PNG photos, then submit for review.',
          },
        });
        return;
      }

      const wasPublished = property?.status === 'PUBLISHED';
      const updated = await updateProperty(numericId, payload);
      setProperty(updated);
      setNotice(
        wasPublished && updated.status === 'PENDING'
          ? 'Changes saved. This published listing has returned to PENDING for admin re-review.'
          : 'Listing details saved.',
      );
    } catch (err) {
      if (err instanceof ApiClientError) {
        setServerFieldErrors(toFieldErrorMap(err));
        setServerError({ code: err.code, message: err.message });
      } else {
        setServerError({
          message: 'Could not save listing. Please try again.',
        });
      }
    } finally {
      setIsSubmitting(false);
    }
  }

  async function handleSubmitForReview() {
    if (!property) return;
    setIsLifecycleBusy(true);
    setServerError(null);
    setNotice(null);
    try {
      const updated = await submitProperty(property.id);
      setProperty(updated);
      setNotice('Listing submitted for admin review.');
    } catch (err) {
      if (err instanceof ApiClientError) {
        setServerError({ code: err.code, message: err.message });
      }
    } finally {
      setIsLifecycleBusy(false);
    }
  }

  async function handleArchive() {
    if (!property) return;
    setIsLifecycleBusy(true);
    setServerError(null);
    setNotice(null);
    try {
      const updated = await archiveProperty(property.id);
      setProperty(updated);
      setConfirmArchive(false);
      setNotice('Listing has been archived.');
    } catch (err) {
      if (err instanceof ApiClientError) {
        setServerError({ code: err.code, message: err.message });
      }
    } finally {
      setIsLifecycleBusy(false);
    }
  }

  function handleImageUploaded(image: PropertyImageResponse) {
    setProperty((prev) =>
      prev ? { ...prev, images: [...prev.images, image] } : prev,
    );
  }

  if (!isValidId) {
    return (
      <div className="container page-stack">
        <section className="card state-card" role="alert">
          <h1>Invalid listing ID</h1>
          <Link to="/owner/properties" className="btn btn--primary">
            Back to my listings
          </Link>
        </section>
      </div>
    );
  }

  if (isLoading) {
    return (
      <div className="container page-stack">
        <div className="card state-card" role="status" aria-live="polite">
          <p className="muted">Loading listing&hellip;</p>
        </div>
      </div>
    );
  }

  if (isEditMode && (loadError || !property)) {
    return (
      <div className="container page-stack">
        <section className="card state-card" role="alert">
          <p className="eyebrow">{loadError?.code ?? 'NOT_FOUND'}</p>
          <h1>Could not load listing</h1>
          <p className="muted">
            {loadError?.message ?? 'This listing does not exist.'}
          </p>
          <Link to="/owner/properties" className="btn btn--primary">
            Back to my listings
          </Link>
        </section>
      </div>
    );
  }

  if (isEditMode && property && user && property.ownerId !== user.id) {
    return (
      <div className="container page-stack">
        <section className="card state-card" role="alert">
          <p className="eyebrow">403 &middot; Forbidden</p>
          <h1>You do not own this listing</h1>
          <p className="muted">
            Owners can edit, upload images to, submit, or archive only their own
            listings.
          </p>
          <Link to="/owner/properties" className="btn btn--primary">
            Back to my listings
          </Link>
        </section>
      </div>
    );
  }

  const isArchived = property?.status === 'ARCHIVED';
  const canSubmit =
    property?.status === 'DRAFT' || property?.status === 'REJECTED';

  return (
    <div className="container page-stack">
      <div className="breadcrumb-row">
        <Link to="/owner/properties" className="back-link">
          &larr; Back to my listings
        </Link>

        {property && (
          <Link
            to={`/properties/${property.id}`}
            className="btn btn--secondary btn--sm"
          >
            Preview listing
          </Link>
        )}
      </div>

      <div className="section__row">
        <div>
          <p className="eyebrow">
            {isEditMode ? 'Edit listing' : 'New draft'}
          </p>
          <h1>{isEditMode ? property?.title : 'Create a rental listing'}</h1>
        </div>
        {property && <PropertyStatusBadge status={property.status} />}
      </div>

      {notice && <AlertBanner tone="success">{notice}</AlertBanner>}

      {property?.status === 'PUBLISHED' && (
        <AlertBanner tone="warning" title="Re-review rule">
          Editing a published listing returns its status to{' '}
          <strong>PENDING</strong> until an admin approves the update.
        </AlertBanner>
      )}

      {isArchived && (
        <AlertBanner tone="info" title="Archived listing">
          Archived listings are read-only and cannot be edited or receive new
          photos.
        </AlertBanner>
      )}

      <div className="card editor-card">
        <PropertyForm
          key={property ? `${property.id}-${property.updatedAt}` : 'new'}
          initial={property ?? undefined}
          submitLabel={isEditMode ? 'Save changes' : 'Create draft'}
          isSubmitting={isSubmitting}
          disabled={Boolean(isArchived)}
          serverError={serverError}
          serverFieldErrors={serverFieldErrors}
          onSubmit={handleSave}
        />

        {property && !isArchived && (
          <div className="lifecycle-bar">
            <p className="muted small">
              Current status: <strong>{property.status}</strong>
            </p>
            <div className="inline-actions">
              {canSubmit && (
                <button
                  type="button"
                  className="btn btn--primary btn--sm"
                  disabled={isLifecycleBusy}
                  onClick={() => void handleSubmitForReview()}
                >
                  {isLifecycleBusy ? 'Submitting…' : 'Submit for review'}
                </button>
              )}

              {!confirmArchive ? (
                <button
                  type="button"
                  className="btn btn--danger btn--sm"
                  disabled={isLifecycleBusy}
                  onClick={() => setConfirmArchive(true)}
                >
                  Archive listing
                </button>
              ) : (
                <div className="inline-confirm">
                  <button
                    type="button"
                    className="btn btn--danger btn--sm"
                    disabled={isLifecycleBusy}
                    onClick={() => void handleArchive()}
                  >
                    {isLifecycleBusy ? 'Archiving…' : 'Confirm archive'}
                  </button>
                  <button
                    type="button"
                    className="btn btn--secondary btn--sm"
                    disabled={isLifecycleBusy}
                    onClick={() => setConfirmArchive(false)}
                  >
                    Cancel
                  </button>
                </div>
              )}
            </div>
          </div>
        )}
      </div>

      {property && (
        <ImageUploader
          propertyId={property.id}
          images={property.images}
          disabled={Boolean(isArchived)}
          onImageUploaded={handleImageUploaded}
        />
      )}
    </div>
  );
}
