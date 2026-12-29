import { useCallback, useEffect, useRef, useState } from 'react';
import { ApiClientError } from '../api/client';
import { fetchHealth } from '../api/health';
import type { HealthCheckResult } from '../api/types';

export type HealthState =
  | { phase: 'loading'; result: HealthCheckResult | null; error: null }
  | { phase: 'healthy'; result: HealthCheckResult; error: null }
  | { phase: 'degraded'; result: HealthCheckResult; error: null }
  | {
      phase: 'error';
      result: null;
      error: ApiClientError;
      checkedAtUtc: string;
    };

async function executeHealthCheck(
  controller: AbortController,
  onState: (next: HealthState) => void,
) {
  try {
    const result = await fetchHealth(controller.signal);
    if (controller.signal.aborted) return;

    onState({
      phase: result.isHealthy ? 'healthy' : 'degraded',
      result,
      error: null,
    });
  } catch (err) {
    if (
      controller.signal.aborted ||
      (err instanceof DOMException && err.name === 'AbortError')
    ) {
      return;
    }

    const apiError =
      err instanceof ApiClientError
        ? err
        : new ApiClientError(
            {
              code: 'UNKNOWN_ERROR',
              message: 'Unexpected error while checking API health.',
              fieldErrors: [],
            },
            0,
          );

    onState({
      phase: 'error',
      result: null,
      error: apiError,
      checkedAtUtc: new Date().toISOString(),
    });
  }
}

export function useHealthCheck() {
  const [state, setState] = useState<HealthState>({
    phase: 'loading',
    result: null,
    error: null,
  });
  const activeControllerRef = useRef<AbortController | null>(null);

  const recheck = useCallback(async () => {
    activeControllerRef.current?.abort();
    const controller = new AbortController();
    activeControllerRef.current = controller;

    setState((prev) => ({
      phase: 'loading',
      result: prev.result,
      error: null,
    }));

    await executeHealthCheck(controller, setState);
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    activeControllerRef.current = controller;
    void executeHealthCheck(controller, setState);

    return () => {
      controller.abort();
    };
  }, []);

  return { state, recheck };
}
