import type {
  MobileDirectoryItem,
  PageResponse,
} from '../../types/attendance.types';
import { apiClient } from './apiClient';

async function getDirectory(
  path: string,
  search: string,
): Promise<PageResponse<MobileDirectoryItem>> {
  const response = await apiClient.get<PageResponse<MobileDirectoryItem>>(path, {
    params: {
      search: search.trim() || undefined,
      page: 0,
      size: 100,
    },
  });
  return response.data;
}

export function getDealers(search = ''): Promise<PageResponse<MobileDirectoryItem>> {
  return getDirectory('/mobile/dealers', search);
}

export function getFarmers(search = ''): Promise<PageResponse<MobileDirectoryItem>> {
  return getDirectory('/mobile/farmers', search);
}
