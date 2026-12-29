import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from 'react';
import {
  fetchCurrentUser,
  loginUser,
  logoutUser,
  registerUser,
} from '../api/auth';
import { ApiClientError } from '../api/client';
import type { LoginRequest, RegisterRequest, UserResponse } from '../api/types';
import { AuthContext, type AuthContextValue } from './context';

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserResponse | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [sessionError, setSessionError] = useState<ApiClientError | null>(null);

  useEffect(() => {
    const controller = new AbortController();

    async function loadSession() {
      try {
        const current = await fetchCurrentUser(controller.signal);
        if (!controller.signal.aborted) {
          setUser(current);
          setSessionError(null);
        }
      } catch (err) {
        if (
          controller.signal.aborted ||
          (err instanceof DOMException && err.name === 'AbortError')
        ) {
          return;
        }
        if (err instanceof ApiClientError && err.status === 401) {
          setUser(null);
          setSessionError(null);
        } else if (err instanceof ApiClientError) {
          setUser(null);
          setSessionError(err);
        } else {
          setUser(null);
        }
      } finally {
        if (!controller.signal.aborted) {
          setIsLoading(false);
        }
      }
    }

    void loadSession();
    return () => {
      controller.abort();
    };
  }, []);

  const refreshUser = useCallback(async (): Promise<UserResponse | null> => {
    try {
      const current = await fetchCurrentUser();
      setUser(current);
      setSessionError(null);
      return current;
    } catch (err) {
      if (err instanceof ApiClientError && err.status === 401) {
        setUser(null);
        setSessionError(null);
        return null;
      }
      if (err instanceof ApiClientError) {
        setSessionError(err);
      }
      throw err;
    }
  }, []);

  const login = useCallback(async (payload: LoginRequest) => {
    const loggedIn = await loginUser(payload);
    setUser(loggedIn);
    setSessionError(null);
    return loggedIn;
  }, []);

  const register = useCallback(async (payload: RegisterRequest) => {
    const created = await registerUser(payload);
    setUser(created);
    setSessionError(null);
    return created;
  }, []);

  const logout = useCallback(async () => {
    await logoutUser();
    setUser(null);
    setSessionError(null);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isLoading,
      sessionError,
      login,
      register,
      logout,
      refreshUser,
    }),
    [user, isLoading, sessionError, login, register, logout, refreshUser],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
