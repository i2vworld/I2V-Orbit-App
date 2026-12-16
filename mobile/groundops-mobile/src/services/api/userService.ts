import { AUTH_ENDPOINTS } from '../../config/environment';
import type { UserProfile } from '../../types/auth.types';
import { ApiError, apiClient } from './apiClient';

export async function getProfile(): Promise<UserProfile> {
  const response = await apiClient.get<UserProfile>(AUTH_ENDPOINTS.profile);
  const profile = response.data;

  if (
    !profile ||
    typeof profile.id !== 'string' ||
    typeof profile.username !== 'string' ||
    typeof profile.role !== 'string'
  ) {
    throw new ApiError('The server returned an invalid profile.', 0, 'unknown');
  }

  return {
    id: profile.id,
    username: profile.username,
    displayName:
      typeof profile.displayName === 'string' && profile.displayName.trim()
        ? profile.displayName
        : profile.username,
    role: profile.role,
    roleId: typeof profile.roleId === 'string' ? profile.roleId : undefined,
    tenantId: typeof profile.tenantId === 'string' ? profile.tenantId : undefined,
    tenantName: typeof profile.tenantName === 'string' ? profile.tenantName : undefined,
  };
}

export async function changePassword(
  currentPassword: string,
  newPassword: string,
): Promise<void> {
  await apiClient.post('/mobile/profile/change-password', {
    currentPassword,
    newPassword,
  });
}