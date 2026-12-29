import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { AppRoutes } from '../App';
import type { PropertyResponse, UserResponse } from '../api/types';
import { AuthProvider } from '../auth/AuthContext';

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

const OWNER_USER: UserResponse = {
  id: 10,
  name: 'Ravi Owner',
  email: 'ravi@example.com',
  role: 'OWNER',
  status: 'ACTIVE',
  createdAt: '2026-12-29T07:00:00Z',
};

const ADMIN_USER: UserResponse = {
  id: 1,
  name: 'Site Admin',
  email: 'admin@example.com',
  role: 'ADMIN',
  status: 'ACTIVE',
  createdAt: '2026-12-29T07:00:00Z',
};

const SAMPLE_PROPERTY: PropertyResponse = {
  id: 42,
  ownerId: 10,
  title: 'Terrace 3 BHK Residence',
  description: 'Airy residence near metro.',
  city: 'Bengaluru',
  address: '18 Indiranagar',
  type: 'APARTMENT',
  bedrooms: 3,
  monthlyRent: 42000,
  deposit: 120000,
  status: 'PUBLISHED',
  images: [],
  createdAt: '2026-12-29T07:00:00Z',
  updatedAt: '2026-12-29T07:00:00Z',
};

describe('Property workflows (Phase 2)', () => {
  it('warns owner when editing a PUBLISHED listing and updates status to PENDING', async () => {
    const user = userEvent.setup();
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(async (url: string, init?: RequestInit) => {
        if (url === '/api/v1/auth/me') return jsonResponse(OWNER_USER);
        if (url === '/api/v1/properties/42' && (!init?.method || init.method === 'GET')) {
          return jsonResponse(SAMPLE_PROPERTY);
        }
        if (url === '/api/v1/properties/42' && init?.method === 'PUT') {
          return jsonResponse({
            ...SAMPLE_PROPERTY,
            title: 'Terrace 3 BHK Updated',
            status: 'PENDING',
            updatedAt: '2026-12-29T08:00:00Z',
          });
        }
        return jsonResponse({});
      }),
    );

    renderAt('/owner/properties/42/edit');

    await waitFor(() => {
      expect(screen.getByText('Re-review rule')).toBeInTheDocument();
    });

    const titleInput = screen.getByLabelText('Title');
    await user.clear(titleInput);
    await user.type(titleInput, 'Terrace 3 BHK Updated');
    await user.click(screen.getByRole('button', { name: 'Save changes' }));

    await waitFor(() => {
      expect(
        screen.getByText(/returned to PENDING for admin re-review/i),
      ).toBeInTheDocument();
    });
  });

  it('blocks owner from editing another owner listing', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(async (url: string) => {
        if (url === '/api/v1/auth/me') return jsonResponse(OWNER_USER);
        if (url === '/api/v1/properties/99') {
          return jsonResponse({ ...SAMPLE_PROPERTY, id: 99, ownerId: 999 });
        }
        return jsonResponse({});
      }),
    );

    renderAt('/owner/properties/99/edit');

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: 'You do not own this listing' }),
      ).toBeInTheDocument();
    });
  });

  it('allows admin to approve a PENDING listing in the review queue', async () => {
    const user = userEvent.setup();
    const pendingProp: PropertyResponse = {
      ...SAMPLE_PROPERTY,
      id: 55,
      title: 'Pending Studio',
      status: 'PENDING',
    };

    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(async (url: string, init?: RequestInit) => {
        if (url === '/api/v1/auth/me') return jsonResponse(ADMIN_USER);
        if (url.startsWith('/api/v1/properties?')) {
          return jsonResponse({
            items: [pendingProp],
            page: 0,
            size: 20,
            totalElements: 1,
            totalPages: 1,
          });
        }
        if (
          url === '/api/v1/admin/properties/55/decision' &&
          init?.method === 'POST'
        ) {
          return jsonResponse({ ...pendingProp, status: 'PUBLISHED' });
        }
        return jsonResponse({});
      }),
    );

    renderAt('/admin/properties');

    await waitFor(() => {
      expect(screen.getByText('Pending Studio')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: 'Approve' }));

    await waitFor(() => {
      expect(
        screen.getByText('"Pending Studio" approved and published.'),
      ).toBeInTheDocument();
    });
  });

  it('shows 404 message on private/missing listing detail page', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(async (url: string) => {
        if (url === '/api/v1/auth/me') {
          return jsonResponse({ code: 'UNAUTHORIZED', message: 'Auth required', fieldErrors: {} }, 401);
        }
        if (url === '/api/v1/properties/77') {
          return jsonResponse(
            { code: 'PROPERTY_NOT_FOUND', message: 'Property not found', fieldErrors: {} },
            404,
          );
        }
        return jsonResponse({});
      }),
    );

    renderAt('/properties/77');

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: 'Listing not found' }),
      ).toBeInTheDocument();
    });
  });
});
