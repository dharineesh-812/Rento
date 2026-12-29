const API_PREFIX = '/api/v1';

function normalizeOrigin(raw: string | undefined): string {
  if (!raw) return '';
  const trimmed = raw.trim().replace(/\/+$/, '');
  if (!trimmed) return '';

  // Allow relative prefix or explicit http(s) origin only.
  if (trimmed.startsWith('/')) {
    return trimmed;
  }

  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol === 'http:' || parsed.protocol === 'https:') {
      return `${parsed.origin}${parsed.pathname.replace(/\/+$/, '')}`;
    }
  } catch {
    return '';
  }

  return '';
}

export const API_ORIGIN = normalizeOrigin(import.meta.env.VITE_API_BASE_URL);
export const API_BASE_URL = `${API_ORIGIN}${API_PREFIX}`;
export const HEALTH_ENDPOINT = `${API_BASE_URL}/health`;

/**
 * Resolves a backend-relative asset URL (e.g. /api/v1/properties/1/images/2)
 * against the configured API origin when running cross-origin.
 */
export function resolveAssetUrl(path: string): string {
  if (!path) return '';
  if (path.startsWith('http://') || path.startsWith('https://')) {
    try {
      const parsed = new URL(path);
      return parsed.protocol === 'http:' || parsed.protocol === 'https:'
        ? parsed.toString()
        : '';
    } catch {
      return '';
    }
  }
  if (!path.startsWith('/')) {
    return '';
  }
  return API_ORIGIN ? `${API_ORIGIN}${path}` : path;
}
