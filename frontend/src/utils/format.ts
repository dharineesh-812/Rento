import type { PropertyStatus, PropertyType } from '../api/types';

const inrFormatter = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
});

const utcDateFormatter = new Intl.DateTimeFormat('en-GB', {
  day: '2-digit',
  month: 'short',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
  timeZone: 'UTC',
});

export function formatInr(amount: number | string): string {
  const numeric = typeof amount === 'string' ? Number(amount) : amount;
  if (!Number.isFinite(numeric)) return '₹0';
  return inrFormatter.format(numeric);
}

export function formatUtcTimestamp(iso: string | undefined): string {
  if (!iso) return '—';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return `${utcDateFormatter.format(date)} UTC`;
}

const PROPERTY_TYPE_LABELS: Record<PropertyType, string> = {
  APARTMENT: 'Apartment',
  HOUSE: 'House',
  VILLA: 'Villa',
  STUDIO: 'Studio',
  PG: 'PG',
};

export function formatPropertyType(type: PropertyType): string {
  return PROPERTY_TYPE_LABELS[type] ?? type;
}

const PROPERTY_STATUS_LABELS: Record<PropertyStatus, string> = {
  DRAFT: 'Draft',
  PENDING: 'Pending review',
  PUBLISHED: 'Published',
  REJECTED: 'Rejected',
  ARCHIVED: 'Archived',
};

export function formatPropertyStatus(status: PropertyStatus): string {
  return PROPERTY_STATUS_LABELS[status] ?? status;
}

export function formatBedrooms(count: number): string {
  if (count === 0) return 'Studio / 0 BHK';
  return `${count} ${count === 1 ? 'Bedroom' : 'Bedrooms'}`;
}
