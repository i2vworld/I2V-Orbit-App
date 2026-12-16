import { AUTH_ENDPOINTS } from '../../config/environment';
import type { AuthSession, LoginCredentials, LoginResponse } from '../../types/auth.types';
import { ApiError, apiClient } from './apiClient';

function toSession(payload: LoginResponse): AuthSession {
  if (
    !payload ||
    typeof payload.id !== 'string' ||
    typeof payload.username !== 'string' ||
    typeof payload.role !== 'string' ||
    typeof payload.accessToken !== 'string' ||
    !payload.accessToken ||
    typeof payload.expiresAt !== 'number' ||
    payload.expiresAt <= 0
  ) {
    throw new ApiError('The server returned an invalid sign-in response.', 0, 'unknown');
  }

  return {
    id: payload.id,
    username: payload.username,
    displayName:
      typeof payload.displayName === 'string' && payload.displayName.trim()
        ? payload.displayName
        : payload.username,
    role: payload.role,
    accessToken: payload.accessToken,
    tokenType:
      typeof payload.tokenType === 'string' && payload.tokenType
        ? payload.tokenType
        : 'Bearer',
    expiresAt: payload.expiresAt,
  };
}

function shouldFallbackToLegacyLogin(error: unknown): boolean {
  if (!(error instanceof ApiError)) {
    return false;
  }
  if (error.status === 404 || error.status === 405) {
    return true;
  }
  return (
    error.status === 401 &&
    error.serverMessage === 'A valid Bearer token is required.'
  );
}

export async function login(credentials: LoginCredentials): Promise<AuthSession> {
  const body = {
    username: credentials.username.trim(),
    password: credentials.password,
  };

  try {
    const response = await apiClient.post<LoginResponse>(
      AUTH_ENDPOINTS.mobileLogin,
      body,
    );
    return toSession(response.data);
  } catch (error) {
    if (!shouldFallbackToLegacyLogin(error)) {
      throw error;
    }
    const response = await apiClient.post<LoginResponse>(AUTH_ENDPOINTS.legacyLogin, body);
    return toSession(response.data);
  }
}
