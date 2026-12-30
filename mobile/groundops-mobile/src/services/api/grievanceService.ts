import type {
  GrievanceCreateInput,
  GrievanceMutationResult,
  GrievancePage,
  GrievanceRow,
} from '../../types/grievance.types';
import { apiClient } from './apiClient';

const BASE = '/mobile/workspace/grievances';

/** Lists the signed-in user's grievances, optionally filtered by status code ('0'..'3'). */
export async function getGrievances(status = ''): Promise<GrievanceRow[]> {
  const code = status.trim();
  const response = await apiClient.get<GrievancePage>(BASE, {
    params: { status: code || undefined },
  });
  return Array.isArray(response.data?.content) ? response.data.content : [];
}

export async function createGrievance(
  input: GrievanceCreateInput,
): Promise<GrievanceMutationResult> {
  const response = await apiClient.post<GrievanceMutationResult>(BASE, input);
  return response.data;
}

export async function getGrievance(id: string): Promise<GrievanceRow> {
  const response = await apiClient.get<GrievanceRow>(`${BASE}/${encodeURIComponent(id)}`);
  return response.data;
}
