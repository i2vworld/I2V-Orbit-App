export interface ExpenseSettings {
  addWindowDays: number;
  editWindowDays: number;
  maxBillPhotos: number;
  billRequiredFrom: number;
}

export interface ExpenseDetailItem {
  expenseTypeId: string;
  expenseType: string;
  expenseSubTypeId: string;
  expenseSubType: string;
  amount: number;
  proofs: string[];
}

export interface ExpenseActivityInfo {
  activityLocalId: string;
  activityType: string;
  activityName: string;
  crop: string | null;
  brand: string | null;
  date: string | null;
  village: string | null;
  acres: number | string | null;
  farmersCount: number | null;
  remarks: string | null;
}

export interface ExpenseApprovalHistoryEntry {
  status: string;
  statusLabel: string;
  approvedBy: string | null;
  approvedDate: string | null;
  remarks: string | null;
}

export interface ExpenseDetail {
  id: string;
  userName: string | null;
  employeeName: string | null;
  expenseType: string | null;
  amount: string;
  claimedOn: string;
  status: string;
  statusLabel: string;
  remarks: string | null;
  supervisorUserName: string | null;
  items: ExpenseDetailItem[];
  proofs: string[];
  activity: ExpenseActivityInfo | null;
  approvalHistory: ExpenseApprovalHistoryEntry[];
  approvalRemarks: string | null;
  canApprove: boolean;
  canEdit: boolean;
  editWindowEndsOn: string | null;
}

export interface ExpenseClaimItemInput {
  expenseTypeId: string;
  expenseSubTypeId: string;
  amount: number;
}

export interface SubmitExpenseClaimInput {
  expenseId?: string;
  items: ExpenseClaimItemInput[];
  expenseDate: string;
  remarks: string;
  activityId?: string;
  keepProofs?: string[];
}

export interface LocalBillPhoto {
  uri: string;
  fileName: string;
  mimeType: string;
  size?: number;
  /** Web only: the picked File object, appended directly to FormData. */
  file?: Blob;
}

export interface ExpenseMutationResult {
  id: string;
  message: string;
}

export interface ExpenseItemDraft {
  key: string;
  expenseTypeId: string;
  expenseSubTypeId: string;
  amount: string;
}

export type ExpenseApprovalMode = 'approve' | 'reject';

export const MAX_EXPENSE_ITEMS = 10;
