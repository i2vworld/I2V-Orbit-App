export const LEAVE_APPROVAL_FEATURE_ID = 'FT0006';

/** Backend leave status codes: 0 Pending, 1 Supervisor approved, 2 OM approved, 3 Finance approved, 4 Rejected. */
export type LeaveApprovalStatus = '0' | '1' | '2' | '3' | '4';

export type LeaveApprovalMode = 'approve' | 'reject';

export interface LeaveApprovalRow {
  id: string;
  userName: string | null;
  employeeName: string | null;
  roleName: string | null;
  fromDate: string | null;
  toDate: string | null;
  purpose: string | null;
  status: LeaveApprovalStatus;
  statusLabel: string | null;
  remarks: string | null;
  createdAt: string | null;
}

export interface LeaveApprovalListResponse {
  content: LeaveApprovalRow[];
}

export interface LeaveApprovalMutationResult {
  id: string;
  message: string;
}
