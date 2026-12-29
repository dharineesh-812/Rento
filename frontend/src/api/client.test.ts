import { beforeEach, describe, expect, it, vi } from 'vitest';
import { resolveAssetUrl } from '../config/env';
import {
  ApiClientError,
  apiRequest,
  normalizeApiError,
  readCookie,
  toFieldErrorMap,
} from './client';
import { fetchHealth } from './health';

describe('api client', () => {
  beforeEach(() => {
    vi.stubGlobal('fetch', vi.fn());
    document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
  });

  it('sends credentials: include and Accept: application/json on GET', async () => {
    const fetchMock = vi.mocked(fetch);
    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ status: 'UP' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    const result = await apiRequest<{ status: string }>('/health');

    expect(result).toEqual({ data: { status: 'UP' }, status: 200 });
    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/v1/health');
    expect(init?.credentials).toBe('include');
    expect(init?.method).toBe('GET');
    expect((init?.headers as Headers).get('Accept')).toBe('application/json');
  });

  it('attaches X-XSRF-TOKEN on mutating requests when cookie is set', async () => {
    document.cookie = 'XSRF-TOKEN=abc-123; path=/';
    const fetchMock = vi.mocked(fetch);
    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    await apiRequest('/ping', { method: 'POST', body: { hello: 'world' } });

    const [, init] = fetchMock.mock.calls[0];
    const headers = init?.headers as Headers;
    expect(headers.get('X-XSRF-TOKEN')).toBe('abc-123');
    expect(headers.get('Content-Type')).toBe('application/json');
    expect(readCookie('XSRF-TOKEN')).toBe('abc-123');
  });

  it('does not attach X-XSRF-TOKEN on safe GET requests', async () => {
    document.cookie = 'XSRF-TOKEN=abc-123; path=/';
    const fetchMock = vi.mocked(fetch);
    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ status: 'UP' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    await apiRequest('/health', { method: 'GET' });

    const [, init] = fetchMock.mock.calls[0];
    expect((init?.headers as Headers).get('X-XSRF-TOKEN')).toBeNull();
  });

  it('normalizes array-shaped and map-shaped fieldErrors', () => {
    const arrayErr = normalizeApiError(
      {
        code: 'VALIDATION_ERROR',
        message: 'Invalid payload',
        fieldErrors: [{ field: 'email', message: 'Already registered' }],
      },
      400,
      'Bad Request',
    );
    expect(arrayErr.code).toBe('VALIDATION_ERROR');
    expect(arrayErr.fieldErrors).toEqual([
      { field: 'email', message: 'Already registered' },
    ]);

    const mapErr = normalizeApiError(
      {
        code: 'VALIDATION_ERROR',
        message: 'Invalid payload',
        fieldErrors: { password: 'Too weak' },
      },
      400,
      'Bad Request',
    );
    expect(mapErr.fieldErrors).toEqual([
      { field: 'password', message: 'Too weak' },
    ]);
  });

  it('throws ApiClientError for non-OK JSON responses', async () => {
    const fetchMock = vi.mocked(fetch);
    fetchMock.mockResolvedValueOnce(
      new Response(
        JSON.stringify({
          code: 'SERVICE_UNAVAILABLE',
          message: 'Database not ready',
          fieldErrors: [],
        }),
        {
          status: 503,
          statusText: 'Service Unavailable',
          headers: { 'Content-Type': 'application/json' },
        },
      ),
    );

    await expect(apiRequest('/health')).rejects.toMatchObject({
      name: 'ApiClientError',
      code: 'SERVICE_UNAVAILABLE',
      message: 'Database not ready',
      status: 503,
      fieldErrors: [],
    });
  });

  it('normalizes non-JSON 200 responses as INVALID_RESPONSE', async () => {
    const fetchMock = vi.mocked(fetch);
    fetchMock.mockResolvedValueOnce(
      new Response('<html>Not JSON</html>', {
        status: 200,
        headers: { 'Content-Type': 'text/html' },
      }),
    );

    await expect(apiRequest('/health')).rejects.toMatchObject({
      code: 'INVALID_RESPONSE',
      status: 200,
    });
  });

  it('normalizes network errors as NETWORK_ERROR', async () => {
    const fetchMock = vi.mocked(fetch);
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'));

    await expect(apiRequest('/health')).rejects.toMatchObject({
      name: 'ApiClientError',
      code: 'NETWORK_ERROR',
      status: 0,
    });
  });

  it('fetchHealth parses UP status and marks healthy', async () => {
    const fetchMock = vi.mocked(fetch);
    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ status: 'up' }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    const health = await fetchHealth();
    expect(health.status).toBe('UP');
    expect(health.isHealthy).toBe(true);
    expect(health.endpoint).toBe('/api/v1/health');
    expect(health.httpStatus).toBe(200);
    expect(Date.parse(health.checkedAtUtc)).not.toBeNaN();
  });

  it('fetchHealth rejects payloads without a status field', async () => {
    const fetchMock = vi.mocked(fetch);
    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    await expect(fetchHealth()).rejects.toBeInstanceOf(ApiClientError);
  });

  it('omits Content-Type for FormData uploads and maps fieldErrors cleanly', async () => {
    const fetchMock = vi.mocked(fetch);
    fetchMock.mockResolvedValueOnce(
      new Response(JSON.stringify({ id: 1, url: '/api/v1/properties/1/images/1', contentType: 'image/png', position: 0 }), {
        status: 201,
        headers: { 'Content-Type': 'application/json' },
      }),
    );

    const formData = new FormData();
    formData.append('file', new File(['abc'], 'a.png', { type: 'image/png' }));
    await apiRequest('/properties/1/images', { method: 'POST', body: formData });

    const [, init] = fetchMock.mock.calls[0];
    expect((init?.headers as Headers).get('Content-Type')).toBeNull();

    const err = normalizeApiError(
      { code: 'VALIDATION_ERROR', message: 'Bad', fieldErrors: { email: 'Taken' } },
      400,
      'Bad Request',
    );
    expect(toFieldErrorMap(err)).toEqual({ email: 'Taken' });
  });

  it('resolves relative asset URLs safely and rejects unsafe schemes', () => {
    expect(resolveAssetUrl('/api/v1/properties/1/images/2')).toBe(
      '/api/v1/properties/1/images/2',
    );
    expect(resolveAssetUrl('javascript:alert(1)')).toBe('');
    expect(resolveAssetUrl('https://cdn.example.com/a.png')).toBe(
      'https://cdn.example.com/a.png',
    );
  });
});
