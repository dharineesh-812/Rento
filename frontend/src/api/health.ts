import { HEALTH_ENDPOINT } from '../config/env';
import { ApiClientError, apiRequest } from './client';
import type { HealthApiResponse, HealthCheckResult } from './types';

function nowMs(): number {
  return typeof performance !== 'undefined' ? performance.now() : Date.now();
}

export async function fetchHealth(
  signal?: AbortSignal,
): Promise<HealthCheckResult> {
  const startedAt = nowMs();
  const { data, status } = await apiRequest<HealthApiResponse>('/health', {
    method: 'GET',
    signal,
  });
  const latencyMs = Math.max(0, Math.round(nowMs() - startedAt));

  if (typeof data !== 'object' || data === null || typeof data.status !== 'string') {
    throw new ApiClientError(
      {
        code: 'INVALID_HEALTH_PAYLOAD',
        message:
          'The /api/v1/health response did not include a valid status field.',
        fieldErrors: [],
      },
      status,
    );
  }

  const normalizedStatus = data.status.trim().toUpperCase();

  return {
    status: normalizedStatus,
    isHealthy: normalizedStatus === 'UP' || normalizedStatus === 'OK',
    endpoint: HEALTH_ENDPOINT,
    httpStatus: status,
    latencyMs,
    checkedAtUtc: new Date().toISOString(),
    raw: data,
  };
}
