import { API_BASE_URL } from '../config/env';
import type { ApiErrorPayload, ApiFieldError } from './types';

const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS', 'TRACE']);
const DEFAULT_TIMEOUT_MS = 8000;

export class ApiClientError extends Error implements ApiErrorPayload {
  readonly code: string;
  readonly fieldErrors: ApiFieldError[];
  readonly status: number;

  constructor(payload: ApiErrorPayload, status: number) {
    super(payload.message);
    this.name = 'ApiClientError';
    this.code = payload.code;
    this.fieldErrors = payload.fieldErrors;
    this.status = status;
  }
}

function normalizeFieldErrors(raw: unknown): ApiFieldError[] {
  if (Array.isArray(raw)) {
    return raw
      .filter(
        (item): item is Record<string, unknown> =>
          typeof item === 'object' && item !== null,
      )
      .map((item) => ({
        field: typeof item.field === 'string' ? item.field : 'unknown',
        message:
          typeof item.message === 'string' ? item.message : 'Invalid value.',
      }));
  }

  if (typeof raw === 'object' && raw !== null) {
    return Object.entries(raw as Record<string, unknown>).map(
      ([field, value]) => ({
        field,
        message: typeof value === 'string' ? value : String(value ?? ''),
      }),
    );
  }

  return [];
}

export function toFieldErrorMap(error: ApiClientError): Record<string, string> {
  const map: Record<string, string> = {};
  for (const item of error.fieldErrors) {
    if (!(item.field in map)) {
      map[item.field] = item.message;
    }
  }
  return map;
}

export function normalizeApiError(
  body: unknown,
  status: number,
  statusText: string,
): ApiClientError {
  if (typeof body === 'object' && body !== null) {
    const record = body as Record<string, unknown>;
    const code =
      typeof record.code === 'string' && record.code.trim()
        ? record.code.trim()
        : `HTTP_${status}`;
    const message =
      typeof record.message === 'string' && record.message.trim()
        ? record.message.trim()
        : statusText || `Request failed with status ${status}.`;
    const fieldErrors = normalizeFieldErrors(record.fieldErrors);

    return new ApiClientError({ code, message, fieldErrors }, status);
  }

  return new ApiClientError(
    {
      code: status > 0 ? `HTTP_${status}` : 'NETWORK_ERROR',
      message: statusText || 'Unable to reach the backend API.',
      fieldErrors: [],
    },
    status,
  );
}

export function readCookie(name: string): string | null {
  if (typeof document === 'undefined' || !document.cookie) return null;
  const target = `${encodeURIComponent(name)}=`;
  const parts = document.cookie.split(';');
  for (const part of parts) {
    const trimmed = part.trim();
    if (trimmed.startsWith(target)) {
      return decodeURIComponent(trimmed.slice(target.length));
    }
  }
  return null;
}

function buildUrl(path: string): string {
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  return `${API_BASE_URL}${normalizedPath}`;
}

export interface ApiRequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown;
  timeoutMs?: number;
}

export async function apiRequest<T>(
  path: string,
  options: ApiRequestOptions = {},
): Promise<{ data: T; status: number }> {
  const {
    body,
    headers: rawHeaders,
    method = 'GET',
    signal,
    timeoutMs = DEFAULT_TIMEOUT_MS,
    ...rest
  } = options;

  const upperMethod = method.toUpperCase();
  const headers = new Headers(rawHeaders);
  if (!headers.has('Accept')) {
    headers.set('Accept', 'application/json');
  }

  let serializedBody: BodyInit | undefined;
  if (body !== undefined) {
    if (body instanceof FormData) {
      serializedBody = body;
    } else {
      if (!headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json');
      }
      serializedBody = JSON.stringify(body);
    }
  }

  if (!SAFE_METHODS.has(upperMethod) && !headers.has('X-XSRF-TOKEN')) {
    const csrfToken = readCookie('XSRF-TOKEN');
    if (csrfToken) {
      headers.set('X-XSRF-TOKEN', csrfToken);
    }
  }

  const controller = new AbortController();
  let timedOut = false;

  const onExternalAbort = () => controller.abort();
  if (signal) {
    if (signal.aborted) {
      controller.abort();
    } else {
      signal.addEventListener('abort', onExternalAbort, { once: true });
    }
  }

  const timeoutId = globalThis.setTimeout(() => {
    timedOut = true;
    controller.abort();
  }, timeoutMs);

  try {
    const response = await fetch(buildUrl(path), {
      ...rest,
      method: upperMethod,
      headers,
      body: serializedBody,
      credentials: 'include',
      signal: controller.signal,
    });

    const contentType = response.headers.get('content-type') ?? '';
    const isJson = contentType.includes('application/json');

    let parsedBody: unknown = null;
    if (response.status !== 204) {
      if (isJson) {
        try {
          parsedBody = await response.json();
        } catch {
          parsedBody = null;
        }
      } else {
        const text = await response.text();
        parsedBody = text ? { message: text.slice(0, 300) } : null;
      }
    }

    if (!response.ok) {
      throw normalizeApiError(parsedBody, response.status, response.statusText);
    }

    if (response.status !== 204 && !isJson) {
      throw new ApiClientError(
        {
          code: 'INVALID_RESPONSE',
          message:
            'Received a non-JSON response from the API endpoint. Confirm the backend server is running and proxying /api/v1.',
          fieldErrors: [],
        },
        response.status,
      );
    }

    return { data: parsedBody as T, status: response.status };
  } catch (error) {
    if (error instanceof ApiClientError) {
      throw error;
    }

    if (timedOut) {
      throw new ApiClientError(
        {
          code: 'REQUEST_TIMEOUT',
          message: `The API request timed out after ${timeoutMs} ms.`,
          fieldErrors: [],
        },
        0,
      );
    }

    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error;
    }

    throw new ApiClientError(
      {
        code: 'NETWORK_ERROR',
        message:
          'Unable to reach the backend API. Make sure the backend server is running.',
        fieldErrors: [],
      },
      0,
    );
  } finally {
    globalThis.clearTimeout(timeoutId);
    signal?.removeEventListener('abort', onExternalAbort);
  }
}
