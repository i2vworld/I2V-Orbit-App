import type {
  ExpenseClaimItemInput,
  LocalBillPhoto,
  SubmitExpenseClaimInput,
} from '../../types/expense.types';
import type {
  ActivityCreateInput,
  DemoCreateInput,
  LeaveCreateInput,
} from '../../types/workspace.types';
import { ApiError } from '../api/apiClient';
import {
  checkIn,
  checkOut,
  getTodayAttendance,
} from '../api/attendanceService';
import { submitExpenseClaim } from '../api/expenseService';
import {
  createActivity,
  createDemo,
  createLeave,
} from '../api/workspaceService';
import { isOfflineError } from './offlineMutations';
import {
  normalizeUsername,
  readOutbox,
  removeAction,
  updateAction,
  type QueuedAction,
} from './outboxStorage';

export interface SyncSummary {
  synced: number;
  failed: number;
  /** Pending actions still waiting to be uploaded after this pass. */
  remaining: number;
  /** True when the pass halted because the server could not be reached. */
  stoppedOffline: boolean;
}

export interface SyncOptions {
  /** Also retry actions that previously failed with a server error. */
  retryFailed?: boolean;
}

const EMPTY_SUMMARY: SyncSummary = {
  synced: 0,
  failed: 0,
  remaining: 0,
  stoppedOffline: false,
};

/** One in-flight pass per user, shared by concurrent callers. */
const inFlight = new Map<string, Promise<SyncSummary>>();

function isStopError(error: unknown): boolean {
  if (isOfflineError(error)) {
    return true;
  }
  // An expired/invalid session is temporary: keep the action pending so it can
  // sync after the user signs in again instead of marking it permanently failed.
  return error instanceof ApiError && error.status === 401;
}

function describeError(error: unknown): string {
  if (error instanceof ApiError) {
    return error.serverMessage || error.message;
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return 'Sync failed.';
}

interface AttendancePayload {
  latitude: string | null;
  longitude: string | null;
}

function readAttendancePayload(
  payload: Record<string, unknown>,
): AttendancePayload {
  return {
    latitude: typeof payload.latitude === 'string' ? payload.latitude : null,
    longitude:
      typeof payload.longitude === 'string' ? payload.longitude : null,
  };
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

/**
 * Rebuilds the API input and appendable bill photos from a persisted
 * `expense_submit` payload. Malformed payloads throw so the action is marked
 * failed instead of sending an invalid claim to the server.
 */
function readExpensePayload(action: QueuedAction): {
  input: SubmitExpenseClaimInput;
  photos: LocalBillPhoto[];
} {
  const payload = action.payload;
  const rawItems = Array.isArray(payload.items) ? payload.items : [];
  const items: ExpenseClaimItemInput[] = [];
  for (const entry of rawItems) {
    if (!isRecord(entry)) {
      continue;
    }
    const amount = Number(entry.amount);
    if (
      typeof entry.expenseTypeId !== 'string' ||
      !entry.expenseTypeId ||
      typeof entry.expenseSubTypeId !== 'string' ||
      !entry.expenseSubTypeId ||
      !Number.isFinite(amount) ||
      amount <= 0
    ) {
      continue;
    }
    items.push({
      expenseTypeId: entry.expenseTypeId,
      expenseSubTypeId: entry.expenseSubTypeId,
      amount,
    });
  }
  if (items.length === 0) {
    throw new Error('Queued expense has no valid items.');
  }
  const input: SubmitExpenseClaimInput = {
    items,
    expenseDate:
      typeof payload.expenseDate === 'string' ? payload.expenseDate : '',
    remarks: typeof payload.remarks === 'string' ? payload.remarks : '',
  };
  if (typeof payload.expenseId === 'string' && payload.expenseId) {
    input.expenseId = payload.expenseId;
  }
  if (typeof payload.activityId === 'string' && payload.activityId) {
    input.activityId = payload.activityId;
  }
  if (Array.isArray(payload.keepProofs)) {
    input.keepProofs = payload.keepProofs.filter(
      (entry): entry is string => typeof entry === 'string',
    );
  }

  const rawPhotos = Array.isArray(payload.billPhotos) ? payload.billPhotos : [];
  const photos: LocalBillPhoto[] = [];
  for (const entry of rawPhotos) {
    if (!isRecord(entry) || typeof entry.uri !== 'string' || !entry.uri.trim()) {
      continue;
    }
    const photo: LocalBillPhoto = {
      uri: entry.uri,
      fileName: typeof entry.fileName === 'string' ? entry.fileName : '',
      mimeType: typeof entry.mimeType === 'string' ? entry.mimeType : '',
    };
    if (typeof entry.size === 'number' && Number.isFinite(entry.size)) {
      photo.size = entry.size;
    }
    photos.push(photo);
  }
  return { input, photos };
}

async function replayAction(action: QueuedAction): Promise<void> {
  switch (action.kind) {
    case 'leave':
      await createLeave(action.payload as unknown as LeaveCreateInput);
      return;
    case 'demo':
      await createDemo(action.payload as unknown as DemoCreateInput);
      return;
    case 'activity':
      await createActivity(action.payload as unknown as ActivityCreateInput);
      return;
    case 'attendance_check_in':
    case 'attendance_check_out': {
      const wantsCheckOut = action.kind === 'attendance_check_out';
      const { latitude, longitude } = readAttendancePayload(action.payload);
      // Best-effort duplicate guard: if an earlier attempt actually reached
      // the server (for example the response timed out), today's attendance
      // already reflects the target state, so skip the duplicate POST.
      const today = await getTodayAttendance();
      if (wantsCheckOut) {
        if (today.state === 'completed') {
          return;
        }
        await checkOut(latitude, longitude);
      } else {
        if (today.state === 'on_duty' || today.state === 'completed') {
          return;
        }
        await checkIn(latitude, longitude);
      }
      return;
    }
    case 'expense_submit': {
      const { input, photos } = readExpensePayload(action);
      await submitExpenseClaim(input, photos);
      return;
    }
    default: {
      // Persisted data is validated on read; this only guards future kinds.
      const unsupported: never = action.kind;
      throw new Error(`Unsupported offline action: ${String(unsupported)}`);
    }
  }
}

async function executeSync(
  username: string,
  retryFailed: boolean,
): Promise<SyncSummary> {
  let synced = 0;
  let failed = 0;
  let stoppedOffline = false;

  const initialQueue = await readOutbox(username);
  // Snapshot ids in FIFO order. Actions enqueued while this pass is running
  // stay queued for the next pass instead of being replayed out of order.
  const eligibleIds = initialQueue
    .filter(
      (action) =>
        action.status === 'pending' || (retryFailed && action.status === 'failed'),
    )
    .map((action) => action.id);

  for (const id of eligibleIds) {
    // Re-read before each item so concurrent edits/removals are respected.
    const current = (await readOutbox(username)).find(
      (action) => action.id === id,
    );
    if (!current) {
      continue;
    }
    if (current.status === 'failed' && !retryFailed) {
      continue;
    }
    try {
      await replayAction(current);
      synced += 1;
      // If this write fails the action stays queued and is retried next pass.
      await removeAction(username, current.id);
    } catch (error) {
      if (isStopError(error)) {
        stoppedOffline = true;
        break;
      }
      failed += 1;
      await updateAction(username, current.id, {
        attempts: current.attempts + 1,
        lastError: describeError(error),
        status: 'failed',
      });
    }
  }

  const remainingQueue = await readOutbox(username);
  const remaining = remainingQueue.filter(
    (action) => action.status === 'pending',
  ).length;
  return { synced, failed, remaining, stoppedOffline };
}

/**
 * Replays a user's queued offline actions in FIFO order.
 *
 * - Network/timeout errors stop the pass and leave the remaining actions
 *   pending for the next attempt (`stoppedOffline: true`).
 * - Other server errors mark the action `failed` with `attempts`/`lastError`
 *   so it is not retried endlessly unless `retryFailed` is requested.
 * - Never rejects; concurrent calls for the same user share one pass.
 */
export function syncOutbox(
  username: string,
  options: SyncOptions = {},
): Promise<SyncSummary> {
  const user = normalizeUsername(username);
  if (!user) {
    return Promise.resolve({ ...EMPTY_SUMMARY });
  }
  const existing = inFlight.get(user);
  if (existing) {
    return existing;
  }
  const retryFailed = options.retryFailed === true;
  let tracked: Promise<SyncSummary>;
  tracked = executeSync(user, retryFailed)
    .catch((): SyncSummary => ({ ...EMPTY_SUMMARY }))
    .finally(() => {
      if (inFlight.get(user) === tracked) {
        inFlight.delete(user);
      }
    });
  inFlight.set(user, tracked);
  return tracked;
}
