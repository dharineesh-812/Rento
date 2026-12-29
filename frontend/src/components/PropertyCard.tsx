import { Link } from 'react-router-dom';
import type { ReactNode } from 'react';
import type { PropertyResponse } from '../api/types';
import { resolveAssetUrl } from '../config/env';
import {
  formatBedrooms,
  formatInr,
  formatPropertyType,
} from '../utils/format';
import { PropertyStatusBadge } from './StatusBadge';

interface PropertyCardProps {
  property: PropertyResponse;
  showStatus?: boolean;
  actions?: ReactNode;
}

function EmptyPhotoPlaceholder({ label }: { label: string }) {
  return (
    <div className="property-card__placeholder" aria-label="No photo uploaded">
      <svg
        viewBox="0 0 24 24"
        fill="none"
        className="placeholder-icon"
        aria-hidden="true"
      >
        <path
          d="M4 11.5 12 5l8 6.5V19a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-7.5Z"
          stroke="currentColor"
          strokeWidth="1.6"
          strokeLinejoin="round"
        />
        <path
          d="M9.5 20v-5.2a.8.8 0 0 1 .8-.8h3.4a.8.8 0 0 1 .8.8V20"
          stroke="currentColor"
          strokeWidth="1.6"
        />
      </svg>
      <span>{label}</span>
    </div>
  );
}

export function PropertyCard({
  property,
  showStatus = false,
  actions,
}: PropertyCardProps) {
  const cover = property.images[0];
  const coverUrl = cover ? resolveAssetUrl(cover.url) : '';

  return (
    <article className="card property-card">
      <Link
        to={`/properties/${property.id}`}
        className="property-card__media"
        aria-label={`View ${property.title}`}
      >
        {coverUrl ? (
          <img
            src={coverUrl}
            alt={property.title}
            className="property-card__img"
            loading="lazy"
          />
        ) : (
          <EmptyPhotoPlaceholder label="No photos yet" />
        )}
        {showStatus && (
          <div className="property-card__status-overlay">
            <PropertyStatusBadge status={property.status} />
          </div>
        )}
      </Link>

      <div className="property-card__body">
        <div className="property-card__meta-top">
          <span className="eyebrow">{property.city}</span>
          <span className="property-card__type">
            {formatPropertyType(property.type)}
          </span>
        </div>

        <h3 className="property-card__title">
          <Link to={`/properties/${property.id}`}>{property.title}</Link>
        </h3>

        <p className="muted small property-card__specs">
          {formatBedrooms(property.bedrooms)} &middot; {property.images.length}{' '}
          {property.images.length === 1 ? 'photo' : 'photos'}
        </p>

        <div className="property-card__footer">
          <p className="property-card__price">
            <strong>{formatInr(property.monthlyRent)}</strong>
            <span className="muted small"> / month</span>
          </p>
          <span className="muted small">
            Deposit {formatInr(property.deposit)}
          </span>
        </div>

        {actions && <div className="property-card__actions">{actions}</div>}
      </div>
    </article>
  );
}
