import type { MobileAttendance } from '../../types/attendance.types';
import type {
  LocalBillPhoto,
  SubmitExpenseClaimInput,
} from '../../types/expense.types';
import type {
  ActivityCreateInput,
  DemoCreateInput,
  LeaveCreateInput,
  MutationResult,
} from '../../types/workspace.types';
import { ApiError } from '../api/apiClient';
import { checkIn, checkOut } from '../api/attendanceService';
import { submitExpenseClaim } from '../api/expenseService';
import {
  createActivity,
  createDemo,
  createLeave,
} from '../api/workspaceService';
import { enqueueAction } from './outboxStorage';

export {
  OfflineQueueFullError,
  OfflineStorageError,
} from './outboxStorage';

export const OFFLINE_SAVED_MESSAGE =
  'Saved offline. It will sync automatically when you are online.';

export interface ResilientMutationResult {
  queued: boolean;
  message: string;
  id?: string;
}

export interface ResilientAttendanceResult {
  queued: boolean;
  /** Server response, present only when the request completed online. */
  attendance?: MobileAttendance;
}

export interface QueuedExpenseItem {
  expenseTypeId: string;
  expenseSubTypeId: string;
  amount: string;
}

export interface QueuedExpenseBillPhoto {
  uri: string;
  fileName: string;
  mimeType: string;
  size?: number;
}

/** Serializable payload stored in the outbox for `expense_submit` actions. */
export interface QueuedExpenseSubmitPayload {
  expenseId?: string;
  items: QueuedExpenseItem[];
  expenseDate: string;
  remarks: string;
  activityId?: string;
  keepProofs?: string[];
  billPhotos: QueuedExpenseBillPhoto[];
}

/**
 * True only when the request never produced an HTTP response (no connection or
 * timeout). HTTP errors reached the server and must surface as real errors
 * rather than being replayed later.
 */
export function isOfflineError(error: unknown): boolean {
  return (
    error instanceof ApiError &&
    (error.kind === 'network' || error.kind === 'timeout')
  );
}

function toResilientResult(result: MutationResult): ResilientMutationResult {
  return { queued: false, message: result.message, id: result.id };
}

async function runOrQueueMutation(
  username: string,
  kind: 'leave' | 'demo' | 'activity',
  payload: object,
  send: () => Promise<MutationResult>,
): Promise<ResilientMutationResult> {
  try {
    return toResilientResult(await send());
  } catch (error) {
    if (!isOfflineError(error)) {
      throw error;
    }
    // Storage failures (queue full, unreadable storage) propagate so the
    // caller never reports a change as saved when it was not.
    await enqueueAction(username, kind, payload);
    return { queued: true, message: OFFLINE_SAVED_MESSAGE };
  }
}

export function submitLeaveResilient(
  username: string,
  input: LeaveCreateInput,
): Promise<ResilientMutationResult> {
  return runOrQueueMutation(username, 'leave', input, () =>
    createLeave(input),
  );
}

export function createDemoResilient(
  username: string,
  input: DemoCreateInput,
): Promise<ResilientMutationResult> {
  return runOrQueueMutation(username, 'demo', input, () => createDemo(input));
}

export function createActivityResilient(
  username: string,
  input: ActivityCreateInput,
): Promise<ResilientMutationResult> {
  return runOrQueueMutation(username, 'activity', input, () =>
    createActivity(input),
  );
}

function serializeBillPhotos(photos: LocalBillPhoto[]): QueuedExpenseBillPhoto[] {
  const serialized: QueuedExpenseBillPhoto[] = [];
  for (const photo of photos) {
    if (!photo || typeof photo.uri !== 'string' || !photo.uri.trim()) {
      continue;
    }
    const entry: QueuedExpenseBillPhoto = {
      uri: photo.uri,
      fileName: typeof photo.fileName === 'string' ? photo.fileName : '',
      mimeType: typeof photo.mimeType === 'string' ? photo.mimeType : '',
    };
    if (typeof photo.size === 'number' && Number.isFinite(photo.size)) {
      entry.size = photo.size;
    }
    serialized.push(entry);
  }
  return serialized;
}

/**
 * Submits an expense claim (create or edit). When the server cannot be
 * reached, the claim and its bill photo references are queued in the outbox
 * and replayed by `syncOutbox` once online. Storage failures (queue full,
 * unreadable storage) propagate so the caller never reports a false save.
 */
export async function submitExpenseClaimResilient(
  username: string,
  input: SubmitExpenseClaimInput,
  billPhotos: LocalBillPhoto[],
): Promise<ResilientMutationResult> {
  try {
    const result = await submitExpenseClaim(input, billPhotos);
    return { queued: false, ...result };
  } catch (error) {
    if (!isOfflineError(error)) {
      throw error;
    }
    const payload: QueuedExpenseSubmitPayload = {
      items: input.items.map((item) => ({
        expenseTypeId: item.expenseTypeId,
        expenseSubTypeId: item.expenseSubTypeId,
        amount: String(item.amount),
      })),
      expenseDate: input.expenseDate,
      remarks: input.remarks,
      billPhotos: serializeBillPhotos(billPhotos),
    };
    if (input.expenseId) {
      payload.expenseId = input.expenseId;
    }
    if (input.activityId) {
      payload.activityId = input.activityId;
    }
    if (input.keepProofs !== undefined) {
      payload.keepProofs = [...input.keepProofs];
    }
    await enqueueAction(username, 'expense_submit', payload);
    return { queued: true, message: OFFLINE_SAVED_MESSAGE };
  }
}

export async function attendanceActionResilient(
  username: string,
  action: 'check_in' | 'check_out',
  latitude?: string | null,
  longitude?: string | null,
): Promise<ResilientAttendanceResult> {
  try {
    const attendance =
      action === 'check_in'
        ? await checkIn(latitude, longitude)
        : await checkOut(latitude, longitude);
    return { queued: false, attendance };
  } catch (error) {
    if (!isOfflineError(error)) {
      throw error;
    }
    await enqueueAction(
      username,
      action === 'check_in' ? 'attendance_check_in' : 'attendance_check_out',
      { latitude: latitude ?? null, longitude: longitude ?? null },
    );
    return { queued: true };
  }
}
