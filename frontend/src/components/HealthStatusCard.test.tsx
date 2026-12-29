import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ApiClientError } from '../api/client';
import { HealthStatusCard } from './HealthStatusCard';

describe('HealthStatusCard', () => {
  it('renders loading state and disables recheck', () => {
    render(
      <HealthStatusCard
        state={{ phase: 'loading', result: null, error: null }}
        onRecheck={vi.fn()}
      />,
    );

    expect(screen.getByText('Checking')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Checking…' })).toBeDisabled();
  });

  it('renders connected state details when healthy', () => {
    render(
      <HealthStatusCard
        state={{
          phase: 'healthy',
          result: {
            status: 'UP',
            isHealthy: true,
            endpoint: '/api/v1/health',
            httpStatus: 200,
            latencyMs: 14,
            checkedAtUtc: '2026-12-29T07:00:00.000Z',
            raw: { status: 'UP' },
          },
          error: null,
        }}
        onRecheck={vi.fn()}
      />,
    );

    expect(screen.getByText('Connected')).toBeInTheDocument();
    expect(screen.getByText('UP')).toBeInTheDocument();
    expect(screen.getByText('14 ms')).toBeInTheDocument();
    expect(screen.getByText('2026-12-29T07:00:00.000Z')).toBeInTheDocument();
  });

  it('renders standard error envelope and triggers recheck on click', async () => {
    const user = userEvent.setup();
    const onRecheck = vi.fn();

    render(
      <HealthStatusCard
        state={{
          phase: 'error',
          result: null,
          error: new ApiClientError(
            {
              code: 'NETWORK_ERROR',
              message: 'Backend unavailable',
              fieldErrors: [{ field: 'server', message: 'Connection refused' }],
            },
            0,
          ),
          checkedAtUtc: '2026-12-29T07:00:00.000Z',
        }}
        onRecheck={onRecheck}
        expanded
      />,
    );

    expect(screen.getByText('Backend offline')).toBeInTheDocument();
    expect(screen.getByText('NETWORK_ERROR')).toBeInTheDocument();
    expect(screen.getByText('Backend unavailable')).toBeInTheDocument();
    expect(screen.getByText('server: Connection refused')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Recheck API' }));
    expect(onRecheck).toHaveBeenCalledTimes(1);
  });
});
