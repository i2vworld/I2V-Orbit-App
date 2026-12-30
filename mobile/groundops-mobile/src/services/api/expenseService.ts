import { API_BASE_URL } from '../../config/environment';
import type {
  ExpenseDetail,
  ExpenseMutationResult,
  ExpenseSettings,
  LocalBillPhoto,
  SubmitExpenseClaimInput,
} from '../../types/expense.types';
import { apiClient } from './apiClient';

const BASE = '/mobile/workspace/expenses';
const SUBMIT_TIMEOUT_MS = 90_000;

export const DEFAULT_EXPENSE_SETTINGS: ExpenseSettings = {
  addWindowDays: 7,
  editWindowDays: 3,
  maxBillPhotos: 3,
  billRequiredFrom: 500,
};

/** API origin derived from API_BASE_URL by stripping a trailing `/api` segment. */
const API_ORIGIN = API_BASE_URL.replace(/\/api\/?$/i, '');

/**
 * Turns a proof path returned by the backend (e.g. `/api/mobile/workspace/expenses/proofs/<file>`)
 * into an absolute URL. Absolute http(s) URLs and local/data URIs are returned unchanged.
 */
export function resolveProofUrl(path: string): string {
  const value = (path ?? '').trim();
  if (!value) {
    return '';
  }
  if (/^(?:https?:|data:|blob:|file:|content:)/i.test(value)) {
    return value;
  }
  const suffix = value.startsWith('/') ? value : `/${value}`;
  return `${API_ORIGIN}${suffix}`;
}

export async function getExpenseSettings(): Promise<ExpenseSettings> {
  const response = await apiClient.get<ExpenseSettings>(`${BASE}/settings`);
  return normalizeSettings(response.data);
}

export async function getExpenseDetail(id: string): Promise<ExpenseDetail> {
  const response = await apiClient.get<ExpenseDetail>(`${BASE}/${encodeURIComponent(id)}`);
  return response.data;
}

export async function submitExpenseClaim(
  input: SubmitExpenseClaimInput,
  billPhotos: LocalBillPhoto[],
): Promise<ExpenseMutationResult> {
  const form = new FormData();
  if (input.expenseId) {
    form.append('expenseId', input.expenseId);
  }
  form.append(
    'items',
    JSON.stringify(
      input.items.map((item) => ({
        expenseTypeId: item.expenseTypeId,
        expenseSubTypeId: item.expenseSubTypeId,
        amount: item.amount,
      })),
    ),
  );
  form.append('expenseDate', input.expenseDate);
  form.append('remarks', input.remarks);
  if (input.activityId) {
    form.append('activityId', input.activityId);
  }
  if (input.keepProofs !== undefined) {
    form.append('keepProofs', JSON.stringify(input.keepProofs));
  }
  billPhotos.forEach((photo, index) => {
    if (photo.file) {
      form.append('billPhotos', photo.file, photo.fileName);
    } else {
      form.append('billPhotos', {
        uri: photo.uri,
        name: photo.fileName || `bill-${index + 1}.jpg`,
        type: photo.mimeType || 'image/jpeg',
      } as never);
    }
  });
  const response = await apiClient.post<ExpenseMutationResult>(`${BASE}/submit`, form, {
    timeout: SUBMIT_TIMEOUT_MS,
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return response.data;
}

export async function approveExpense(
  id: string,
  remarks: string,
): Promise<ExpenseMutationResult> {
  const response = await apiClient.post<ExpenseMutationResult>(
    `${BASE}/${encodeURIComponent(id)}/approve`,
    { remarks },
  );
  return response.data;
}

export async function rejectExpense(
  id: string,
  remarks: string,
): Promise<ExpenseMutationResult> {
  const response = await apiClient.post<ExpenseMutationResult>(
    `${BASE}/${encodeURIComponent(id)}/reject`,
    { remarks },
  );
  return response.data;
}

function normalizeSettings(
  raw: Partial<Record<keyof ExpenseSettings, unknown>> | null | undefined,
): ExpenseSettings {
  const pick = (key: keyof ExpenseSettings, fallback: number, min: number): number => {
    const value = Number(raw?.[key]);
    if (!Number.isFinite(value)) {
      return fallback;
    }
    return Math.max(min, Math.floor(value));
  };
  return {
    addWindowDays: pick('addWindowDays', DEFAULT_EXPENSE_SETTINGS.addWindowDays, 0),
    editWindowDays: pick('editWindowDays', DEFAULT_EXPENSE_SETTINGS.editWindowDays, 0),
    maxBillPhotos: pick('maxBillPhotos', DEFAULT_EXPENSE_SETTINGS.maxBillPhotos, 0),
    billRequiredFrom: pick('billRequiredFrom', DEFAULT_EXPENSE_SETTINGS.billRequiredFrom, 0),
  };
}
