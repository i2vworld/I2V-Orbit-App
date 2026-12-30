import type {
  ActivityHistoryPage,
  ActivityHistoryRow,
} from '../../types/activities.types';
import { apiClient } from './apiClient';

const BASE = '/mobile/workspace/activities';
const DEFAULT_LIMIT = 50;

/** Lists the signed-in user's recorded activities, optionally filtered by a search term. */
export async function getActivitiesHistory(search = ''): Promise<ActivityHistoryRow[]> {
  const term = search.trim();
  const response = await apiClient.get<ActivityHistoryPage>(BASE, {
    params: {
      search: term || undefined,
      limit: DEFAULT_LIMIT,
    },
  });
  return Array.isArray(response.data?.content) ? response.data.content : [];
}

export async function getActivityHistory(id: string): Promise<ActivityHistoryRow> {
  const response = await apiClient.get<ActivityHistoryRow>(
    `${BASE}/${encodeURIComponent(id)}`,
  );
  return response.data;
}
