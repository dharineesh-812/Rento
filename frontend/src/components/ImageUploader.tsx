import { useRef, useState, type ChangeEvent } from 'react';
import { ApiClientError } from '../api/client';
import { uploadPropertyImage } from '../api/properties';
import {
  MAX_IMAGES_PER_PROPERTY,
  type PropertyImageResponse,
} from '../api/types';
import { resolveAssetUrl } from '../config/env';
import { validateImageFile } from '../utils/validation';
import { AlertBanner } from './AlertBanner';

interface ImageUploaderProps {
  propertyId: number;
  images: PropertyImageResponse[];
  disabled?: boolean;
  onImageUploaded: (image: PropertyImageResponse) => void;
}

export function ImageUploader({
  propertyId,
  images,
  disabled = false,
  onImageUploaded,
}: ImageUploaderProps) {
  const inputRef = useRef<HTMLInputElement | null>(null);
  const [isUploading, setIsUploading] = useState(false);
  const [error, setError] = useState<{ code?: string; message: string } | null>(
    null,
  );
  const [successMsg, setSuccessMsg] = useState<string | null>(null);

  const remaining = Math.max(0, MAX_IMAGES_PER_PROPERTY - images.length);
  const atLimit = remaining === 0;
  const uploadDisabled = disabled || isUploading || atLimit;

  async function handleFileChange(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file || uploadDisabled) return;

    setError(null);
    setSuccessMsg(null);

    const validationError = validateImageFile(file);
    if (validationError) {
      setError({ code: 'INVALID_IMAGE', message: validationError });
      return;
    }

    setIsUploading(true);
    try {
      const uploaded = await uploadPropertyImage(propertyId, file);
      onImageUploaded(uploaded);
      setSuccessMsg(`Uploaded photo #${uploaded.position + 1}.`);
    } catch (err) {
      if (err instanceof ApiClientError) {
        setError({ code: err.code, message: err.message });
      } else {
        setError({ message: 'Failed to upload image. Please try again.' });
      }
    } finally {
      setIsUploading(false);
    }
  }

  return (
    <section className="card uploader-card" aria-labelledby="photos-heading">
      <div className="uploader-card__header">
        <div>
          <p className="eyebrow">Photos</p>
          <h2 id="photos-heading">
            Listing gallery ({images.length} / {MAX_IMAGES_PER_PROPERTY})
          </h2>
          <p className="muted small">
            JPEG or PNG only, up to 5 MB each. File contents are verified by the
            server.
          </p>
        </div>

        <div>
          <input
            ref={inputRef}
            id="property-image-input"
            type="file"
            accept="image/jpeg,image/png"
            className="sr-only"
            onChange={(e) => void handleFileChange(e)}
            disabled={uploadDisabled}
          />
          <button
            type="button"
            className="btn btn--secondary"
            onClick={() => inputRef.current?.click()}
            disabled={uploadDisabled}
          >
            {isUploading
              ? 'Uploading…'
              : atLimit
                ? 'Maximum reached'
                : 'Upload photo'}
          </button>
        </div>
      </div>

      {error && (
        <AlertBanner tone="error" title="Upload rejected" code={error.code}>
          {error.message}
        </AlertBanner>
      )}
      {successMsg && <AlertBanner tone="success">{successMsg}</AlertBanner>}

      {disabled && (
        <AlertBanner tone="info">
          Archived listings cannot accept new photo uploads.
        </AlertBanner>
      )}

      {images.length === 0 ? (
        <div className="uploader-empty">
          <p className="muted">
            No photos uploaded yet. Add up to {MAX_IMAGES_PER_PROPERTY} JPEG or
            PNG images.
          </p>
        </div>
      ) : (
        <div className="uploader-grid">
          {images.map((img) => (
            <figure key={img.id} className="uploader-thumb">
              <img
                src={resolveAssetUrl(img.url)}
                alt={`Listing photo ${img.position + 1}`}
                loading="lazy"
              />
              <figcaption className="muted small">
                Photo {img.position + 1} &middot;{' '}
                {img.contentType === 'image/png' ? 'PNG' : 'JPEG'}
              </figcaption>
            </figure>
          ))}
        </div>
      )}
    </section>
  );
}
