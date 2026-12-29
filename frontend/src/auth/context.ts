import { createContext } from 'react';
import type { ApiClientError } from '../api/client';
import type { LoginRequest, RegisterRequest, UserResponse } from '../api/types';

export interface AuthContextValue {
  user: UserResponse | null;
  isLoading: boolean;
  sessionError: ApiClientError | null;
  login: (payload: LoginRequest) => Promise<UserResponse>;
  register: (payload: RegisterRequest) => Promise<UserResponse>;
  logout: () => Promise<void>;
  refreshUser: () => Promise<UserResponse | null>;
}

export const AuthContext = createContext<AuthContextValue | null>(null);
