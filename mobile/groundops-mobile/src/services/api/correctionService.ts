import type {
  CorrectionSubmissionResult,
  SubmitCorrectionInput,
} from '../../types/attendance.types';
import { apiClient } from './apiClient';

const BASE = '/mobile/attendance/corrections';

function normalizeResult(payload: unknown): CorrectionSubmissionResult {
  if (!payload || typeof payload !== 'object') {
    return { id: null, message: '' };
  }
  const raw = payload as { id?: unknown; message?: unknown };
  const id =
    typeof raw.id === 'string' || typeof raw.id === 'number' ? raw.id : null;
  const message = typeof raw.message === 'string' ? raw.message.trim() : '';
  return { id, message };
}

/** Submits a new attendance correction request for the authenticated employee. */
export async function submitCorrection(
  input: SubmitCorrectionInput,
): Promise<CorrectionSubmissionResult> {
  const response = await apiClient.post<unknown>(BASE, {
    date: input.date.trim(),
    problem: input.problem.trim(),
  });
  return normalizeResult(response.data);
}
