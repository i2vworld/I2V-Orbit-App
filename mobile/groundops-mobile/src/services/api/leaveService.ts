import type { LeavePage } from '../../types/attendance.types';
import { apiClient } from './apiClient';

/**
 * The current user's leave rows from the existing scoped attendance reporting
 * endpoint. The bearer interceptor applies the server-side workspace scope; the
 * mobile client never invents leave balances.
 */
export async function getMyLeaves(userId: string): Promise<LeavePage> {
  const response = await apiClient.get<LeavePage>('/attendance/leaves', {
    params: {
      userId,
      page: 0,
      size: 50,
    },
  });
  return response.data;
}
