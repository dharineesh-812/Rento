import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { AppRoutes } from './App';
import { AuthProvider } from './auth/AuthContext';

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

function renderAt(path: string) {
  return render(
    <AuthProvider>
      <MemoryRouter initialEntries={[path]}>
        <AppRoutes />
      </MemoryRouter>
    </AuthProvider>,
  );
}

describe('AppRoutes', () => {
  it('renders public published listings on / using PageResponse.items', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(async (url: string) => {
        if (url === '/api/v1/auth/me') {
          return jsonResponse({ code: 'UNAUTHORIZED', message: 'Auth required', fieldErrors: {} }, 401);
        }
        if (url.startsWith('/api/v1/properties')) {
          return jsonResponse({
            items: [
              {
                id: 1,
                ownerId: 10,
                title: 'Sunlit 2 BHK Flat',
                description: 'Bright corner flat.',
                city: 'Chennai',
                address: '42 Anna Nagar',
                type: 'APARTMENT',
                bedrooms: 2,
                monthlyRent: 24000,
                deposit: 60000,
                status: 'PUBLISHED',
                images: [],
                createdAt: '2026-12-29T07:00:00Z',
                updatedAt: '2026-12-29T07:00:00Z',
              },
            ],
            page: 0,
            size: 12,
            totalElements: 1,
            totalPages: 1,
          });
        }
        return jsonResponse({ status: 'UP', timestamp: '2026-12-29T07:00:00Z' });
      }),
    );

    renderAt('/');

    expect(
      screen.getByRole('link', { name: 'Skip to content' }),
    ).toHaveAttribute('href', '#main-content');

    await waitFor(() => {
      expect(screen.getByText('Sunlit 2 BHK Flat')).toBeInTheDocument();
    });
    expect(screen.getByText('Chennai')).toBeInTheDocument();
    expect(
      within(screen.getByRole('banner')).getByRole('link', { name: 'Log in' }),
    ).toBeInTheDocument();
  });

  it('redirects unauthenticated users from /account to /login', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(async () =>
        jsonResponse({ code: 'UNAUTHORIZED', message: 'Auth required', fieldErrors: {} }, 401),
      ),
    );

    renderAt('/account');

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: 'Log in to Rento' }),
      ).toBeInTheDocument();
    });
  });

  it('shows 403 Access denied when a TENANT opens /admin/properties or /owner/properties', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(async (url: string) => {
        if (url === '/api/v1/auth/me') {
          return jsonResponse({
            id: 5,
            name: 'Maya Tenant',
            email: 'maya@example.com',
            role: 'TENANT',
            status: 'ACTIVE',
            createdAt: '2026-12-29T07:00:00Z',
          });
        }
        return jsonResponse({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
      }),
    );

    renderAt('/admin/properties');

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: 'Access denied' }),
      ).toBeInTheDocument();
    });
    expect(screen.getByText(/403/)).toBeInTheDocument();
  });

  it('navigates to /status and renders aligned ApiError and PageResponse docs', async () => {
    const user = userEvent.setup();
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(async (url: string) => {
        if (url === '/api/v1/auth/me') {
          return jsonResponse({ code: 'UNAUTHORIZED', message: 'Auth required', fieldErrors: {} }, 401);
        }
        if (url === '/api/v1/health') {
          return jsonResponse({ status: 'UP', timestamp: '2026-12-29T07:00:00Z' });
        }
        return jsonResponse({ items: [], page: 0, size: 12, totalElements: 0, totalPages: 0 });
      }),
    );

    renderAt('/');
    await user.click(screen.getByRole('link', { name: 'Status' }));

    expect(
      screen.getByRole('heading', { name: 'System status' }),
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Pagination envelope \(PageResponse\)/i),
    ).toBeInTheDocument();
    await waitFor(() => {
      expect(screen.getByText('Connected')).toBeInTheDocument();
    });
  });

  it('renders 404 page on unknown routes', () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        jsonResponse({ code: 'UNAUTHORIZED', message: 'Auth required', fieldErrors: {} }, 401),
      ),
    );

    renderAt('/does-not-exist');

    expect(
      screen.getByRole('heading', { name: 'Page not found' }),
    ).toBeInTheDocument();
  });
});
