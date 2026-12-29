import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { AppRoutes } from '../App';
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

describe('Auth pages (Phase 1)', () => {
  it('register exposes only Tenant and Owner and surfaces EMAIL_EXISTS field error', async () => {
    const user = userEvent.setup();
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(async (url: string) => {
        if (url === '/api/v1/auth/me') {
          return jsonResponse({ code: 'UNAUTHORIZED', message: 'Auth required', fieldErrors: {} }, 401);
        }
        if (url === '/api/v1/auth/register') {
          return jsonResponse(
            {
              code: 'EMAIL_EXISTS',
              message: 'An account with this email already exists',
              fieldErrors: { email: 'Email is already registered' },
            },
            409,
          );
        }
        return jsonResponse({});
      }),
    );

    renderAt('/register');

    expect(screen.queryByRole('button', { name: /admin/i })).not.toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Owner/i }));
    await user.type(screen.getByLabelText('Full name'), 'Ravi Owner');
    await user.type(screen.getByLabelText('Email address'), 'ravi@example.com');
    await user.type(screen.getByLabelText('Password'), 'StrongPass1');
    await user.click(screen.getByRole('button', { name: 'Create account' }));

    await waitFor(() => {
      expect(screen.getByText('EMAIL_EXISTS')).toBeInTheDocument();
    });
    expect(screen.getByText('Email is already registered')).toBeInTheDocument();
  });

  it('register blocks weak password on client before calling API', async () => {
    const user = userEvent.setup();
    const fetchMock = vi.fn().mockImplementation(async () =>
      jsonResponse({ code: 'UNAUTHORIZED', message: 'Auth required', fieldErrors: {} }, 401),
    );
    vi.stubGlobal('fetch', fetchMock);

    renderAt('/register');

    await user.type(screen.getByLabelText('Full name'), 'Maya');
    await user.type(screen.getByLabelText('Email address'), 'maya@example.com');
    await user.type(screen.getByLabelText('Password'), 'weak');
    await user.click(screen.getByRole('button', { name: 'Create account' }));

    expect(
      screen.getByText(
        'Password must be 8-72 characters and include uppercase, lowercase, and a digit',
      ),
    ).toBeInTheDocument();
    expect(
      fetchMock.mock.calls.some(([url]) => url === '/api/v1/auth/register'),
    ).toBe(false);
  });

  it('login surfaces 429 TOO_MANY_REQUESTS and succeeds on valid credentials', async () => {
    const user = userEvent.setup();
    let loginAttempts = 0;

    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(async (url: string) => {
        if (url === '/api/v1/auth/me') {
          return jsonResponse({ code: 'UNAUTHORIZED', message: 'Auth required', fieldErrors: {} }, 401);
        }
        if (url === '/api/v1/auth/login') {
          loginAttempts += 1;
          if (loginAttempts === 1) {
            return jsonResponse(
              {
                code: 'TOO_MANY_REQUESTS',
                message: 'Too many login attempts. Please try again later.',
                fieldErrors: {},
              },
              429,
            );
          }
          return jsonResponse({
            id: 7,
            name: 'Maya Tenant',
            email: 'maya@example.com',
            role: 'TENANT',
            status: 'ACTIVE',
            createdAt: '2026-12-29T07:00:00Z',
          });
        }
        return jsonResponse({});
      }),
    );

    renderAt('/login');

    await user.type(screen.getByLabelText('Email address'), 'maya@example.com');
    await user.type(screen.getByLabelText('Password'), 'StrongPass1');
    await user.click(screen.getByRole('button', { name: 'Log in' }));

    await waitFor(() => {
      expect(screen.getByText('TOO_MANY_REQUESTS')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: 'Log in' }));

    await waitFor(() => {
      expect(
        screen.getByRole('heading', { name: 'Maya Tenant' }),
      ).toBeInTheDocument();
    });
  });
});
