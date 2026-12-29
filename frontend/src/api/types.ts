export interface ApiFieldError {
  field: string;
  message: string;
}

/**
 * Standard API error envelope from backend ApiError record:
 * { code: string, message: string, fieldErrors: Record<string, string> }
 */
export interface ApiErrorPayload {
  code: string;
  message: string;
  fieldErrors: ApiFieldError[];
}

/**
 * Standard paginated list contract from backend PageResponse<T>:
 * { items, page, size, totalElements, totalPages }
 */
export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface HealthApiResponse {
  status: string;
  timestamp?: string;
  [key: string]: unknown;
}

export interface HealthCheckResult {
  status: string;
  isHealthy: boolean;
  endpoint: string;
  httpStatus: number;
  latencyMs: number;
  checkedAtUtc: string;
  raw: HealthApiResponse;
}

/* Phase 1: Accounts (matches UserRole, UserStatus, UserResponse, RegisterRequest, LoginRequest) */
export type UserRole = 'TENANT' | 'OWNER' | 'ADMIN';
export type RegisterRole = 'TENANT' | 'OWNER';
export type UserStatus = 'ACTIVE' | 'SUSPENDED';

export interface UserResponse {
  id: number;
  name: string;
  email: string;
  role: UserRole;
  status: UserStatus;
  createdAt: string;
}

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
  role: RegisterRole;
}

export interface LoginRequest {
  email: string;
  password: string;
}

/* Phase 2: Listings (matches PropertyType, PropertyStatus, PropertyDecision, Property* DTOs) */
export type PropertyType = 'APARTMENT' | 'HOUSE' | 'VILLA' | 'STUDIO' | 'PG';
export type PropertyStatus =
  | 'DRAFT'
  | 'PENDING'
  | 'PUBLISHED'
  | 'REJECTED'
  | 'ARCHIVED';
export type PropertyDecision = 'APPROVE' | 'REJECT';

export interface PropertyImageResponse {
  id: number;
  url: string;
  contentType: string;
  position: number;
}

export interface PropertyResponse {
  id: number;
  ownerId: number;
  title: string;
  description: string;
  city: string;
  address: string;
  type: PropertyType;
  bedrooms: number;
  monthlyRent: number;
  deposit: number;
  status: PropertyStatus;
  images: PropertyImageResponse[];
  createdAt: string;
  updatedAt: string;
}

export interface PropertyRequest {
  title: string;
  description: string;
  city: string;
  address: string;
  type: PropertyType;
  bedrooms: number;
  monthlyRent: number;
  deposit: number;
}

export interface PropertyDecisionRequest {
  decision: PropertyDecision;
}

export const PROPERTY_TYPES: readonly PropertyType[] = [
  'APARTMENT',
  'HOUSE',
  'VILLA',
  'STUDIO',
  'PG',
] as const;

export const PROPERTY_STATUSES: readonly PropertyStatus[] = [
  'DRAFT',
  'PENDING',
  'PUBLISHED',
  'REJECTED',
  'ARCHIVED',
] as const;

export const MAX_IMAGE_BYTES = 5 * 1024 * 1024;
export const MAX_IMAGES_PER_PROPERTY = 8;
export const ALLOWED_IMAGE_TYPES = ['image/jpeg', 'image/png'] as const;
