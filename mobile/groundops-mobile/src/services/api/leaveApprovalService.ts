import type {
  LeaveApprovalListResponse,
  LeaveApprovalMutationResult,
  LeaveApprovalRow,
} from '../../types/leaveApproval.types';
import { apiClient } from './apiClient';

const BASE = '/mobile/workspace/leaves';

/** Pending-ish leave requests awaiting the signed-in supervisor's action. */
export async function getLeaveApprovals(): Promise<LeaveApprovalRow[]> {
  const response = await apiClient.get<LeaveApprovalListResponse>(`${BASE}/approvals`);
  return Array.isArray(response.data?.content) ? response.data.content : [];
}

export async function approveLeave(
  id: string,
  remarks: string,
): Promise<LeaveApprovalMutationResult> {
  const response = await apiClient.post<LeaveApprovalMutationResult>(
    `${BASE}/${encodeURIComponent(id)}/approve`,
    { remarks: remarks.trim() },
  );
  return response.data;
}

export async function rejectLeave(
  id: string,
  remarks: string,
): Promise<LeaveApprovalMutationResult> {
  const response = await apiClient.post<LeaveApprovalMutationResult>(
    `${BASE}/${encodeURIComponent(id)}/reject`,
    { remarks: remarks.trim() },
  );
  return response.data;
}
