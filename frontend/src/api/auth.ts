import { apiRequest } from './client';
import type { LoginRequest, RegisterRequest, UserResponse } from './types';

export async function registerUser(
  payload: RegisterRequest,
): Promise<UserResponse> {
  const { data } = await apiRequest<UserResponse>('/auth/register', {
    method: 'POST',
    body: payload,
  });
  return data;
}

export async function loginUser(payload: LoginRequest): Promise<UserResponse> {
  const { data } = await apiRequest<UserResponse>('/auth/login', {
    method: 'POST',
    body: payload,
  });
  return data;
}

export async function logoutUser(): Promise<void> {
  await apiRequest<void>('/auth/logout', { method: 'POST' });
}

export async function fetchCurrentUser(
  signal?: AbortSignal,
): Promise<UserResponse> {
  const { data } = await apiRequest<UserResponse>('/auth/me', {
    method: 'GET',
    signal,
  });
  return data;
}
