import AsyncStorage from '@react-native-async-storage/async-storage';

/**
 * AsyncStorage-backed, per-user FIFO outbox for mutations captured while the
 * device cannot reach the GroundOps server.
 *
 * Every read-modify-write goes through a per-key promise chain (`withKeyLock`)
 * so concurrent enqueue / sync / update calls cannot clobber each other.
 * Storage keys are scoped by lowercased username, so queued changes survive
 * logout/login and are never visible to another account on the same device.
 */

export type OfflineActionKind =
  | 'leave'
  | 'demo'
  | 'activity'
  | 'attendance_check_in'
  | 'attendance_check_out'
  | 'expense_submit';

export type OfflineActionStatus = 'pending' | 'failed';

export interface QueuedAction {
  id: string;
  kind: OfflineActionKind;
  payload: Record<string, unknown>;
  createdAt: string;
  attempts: number;
  lastError: string | null;
  status: OfflineActionStatus;
}

export type QueuedActionPatch = Partial<
  Pick<QueuedAction, 'attempts' | 'lastError' | 'status'>
>;

export interface OutboxCounts {
  pending: number;
  failed: number;
  /** `lastError` of the most recent failed action, when one exists. */
  lastError: string | null;
}

export class OfflineStorageError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'OfflineStorageError';
  }
}

export class OfflineQueueFullError extends OfflineStorageError {
  constructor(message: string) {
    super(message);
    this.name = 'OfflineQueueFullError';
  }
}

export const MAX_OUTBOX_ITEMS = 200;

export const OUTBOX_KEY_PREFIX = 'groundops.offline.outbox.v1.';
const LAST_SYNCED_KEY_PREFIX = 'groundops.offline.lastSyncedAt.v1.';

const ACTION_KINDS: readonly OfflineActionKind[] = [
  'leave',
  'demo',
  'activity',
  'attendance_check_in',
  'attendance_check_out',
  'expense_submit',
];

type OutboxChangeListener = (normalizedUsername: string) => void;

const listeners = new Set<OutboxChangeListener>();
const locks = new Map<string, Promise<void>>();

export function normalizeUsername(username: string): string {
  return username.trim().toLowerCase();
}

function outboxKey(normalizedUsername: string): string {
  return `${OUTBOX_KEY_PREFIX}${normalizedUsername}`;
}

function lastSyncedKey(normalizedUsername: string): string {
  return `${LAST_SYNCED_KEY_PREFIX}${normalizedUsername}`;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function isOfflineActionKind(value: unknown): value is OfflineActionKind {
  return (
    typeof value === 'string' &&
    (ACTION_KINDS as readonly string[]).includes(value)
  );
}

function parseQueuedAction(value: unknown): QueuedAction | null {
  if (!isRecord(value)) {
    return null;
  }
  const { id, kind, payload, createdAt, attempts, lastError, status } = value;
  if (typeof id !== 'string' || !id) {
    return null;
  }
  if (!isOfflineActionKind(kind) || !isRecord(payload)) {
    return null;
  }
  if (typeof createdAt !== 'string' || !createdAt) {
    return null;
  }
  return {
    id,
    kind,
    payload,
    createdAt,
    attempts:
      typeof attempts === 'number' && Number.isFinite(attempts) && attempts > 0
        ? Math.floor(attempts)
        : 0,
    lastError: typeof lastError === 'string' ? lastError : null,
    status: status === 'failed' ? 'failed' : 'pending',
  };
}

function createActionId(): string {
  const time = Date.now().toString(36);
  const randomA = Math.random().toString(36).slice(2, 10);
  const randomB = Math.random().toString(36).slice(2, 10);
  return `${time}-${randomA}${randomB}`;
}

function withKeyLock<T>(key: string, task: () => Promise<T>): Promise<T> {
  const previous = locks.get(key) ?? Promise.resolve();
  const run = previous.then(task);
  // Keep the stored tail settled so one failed task never blocks the chain.
  const tail = run.then(
    () => undefined,
    () => undefined,
  );
  locks.set(key, tail);
  void tail.then(() => {
    if (locks.get(key) === tail) {
      locks.delete(key);
    }
  });
  return run;
}

/**
 * Loads the queue for a storage key. Missing or corrupt JSON resolves to an
 * empty list; a failing AsyncStorage read throws so mutations do not overwrite
 * an existing queue they could not read.
 */
async function loadActions(key: string): Promise<QueuedAction[]> {
  const raw = await AsyncStorage.getItem(key);
  if (!raw) {
    return [];
  }
  let parsed: unknown;
  try {
    parsed = JSON.parse(raw);
  } catch {
    return [];
  }
  if (!Array.isArray(parsed)) {
    return [];
  }
  const actions: QueuedAction[] = [];
  for (const entry of parsed) {
    const action = parseQueuedAction(entry);
    if (action) {
      actions.push(action);
    }
  }
  return actions;
}

function emitChange(normalizedUsername: string): void {
  for (const listener of Array.from(listeners)) {
    try {
      listener(normalizedUsername);
    } catch {
      // A misbehaving listener must never break outbox writes.
    }
  }
}

function summarizeActions(actions: QueuedAction[]): OutboxCounts {
  let pending = 0;
  let failed = 0;
  let lastError: string | null = null;
  for (const action of actions) {
    if (action.status === 'failed') {
      failed += 1;
      if (action.lastError) {
        lastError = action.lastError;
      }
    } else {
      pending += 1;
    }
  }
  return { pending, failed, lastError };
}

/** Subscribes to outbox writes. Returns an unsubscribe function. */
export function subscribeToOutboxChanges(
  listener: OutboxChangeListener,
): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

/** Reads a user's queue in FIFO order. Corrupt data resolves to `[]`. */
export async function readOutbox(username: string): Promise<QueuedAction[]> {
  const user = normalizeUsername(username);
  if (!user) {
    return [];
  }
  try {
    return await loadActions(outboxKey(user));
  } catch {
    return [];
  }
}

/** Returns pending/failed counts plus the latest failure message. */
export async function readOutboxCounts(username: string): Promise<OutboxCounts> {
  return summarizeActions(await readOutbox(username));
}

/**
 * Appends an action to the end of the user's FIFO queue.
 * Throws `OfflineQueueFullError` at `MAX_OUTBOX_ITEMS` and `OfflineStorageError`
 * when the change cannot be persisted.
 */
export async function enqueueAction(
  username: string,
  kind: OfflineActionKind,
  payload: object,
): Promise<QueuedAction> {
  const user = normalizeUsername(username);
  if (!user) {
    throw new OfflineStorageError(
      'Sign in again before saving changes offline.',
    );
  }
  const key = outboxKey(user);
  const action = await withKeyLock(key, async () => {
    let actions: QueuedAction[];
    try {
      actions = await loadActions(key);
    } catch {
      throw new OfflineStorageError(
        'Offline storage could not be read. Try again.',
      );
    }
    if (actions.length >= MAX_OUTBOX_ITEMS) {
      throw new OfflineQueueFullError(
        `Offline storage is full (${MAX_OUTBOX_ITEMS} changes). Connect to the internet and sync before saving more.`,
      );
    }
    const next: QueuedAction = {
      id: createActionId(),
      kind,
      payload: payload as Record<string, unknown>,
      createdAt: new Date().toISOString(),
      attempts: 0,
      lastError: null,
      status: 'pending',
    };
    try {
      await AsyncStorage.setItem(key, JSON.stringify([...actions, next]));
    } catch {
      throw new OfflineStorageError(
        'This change could not be saved on this device. Try again.',
      );
    }
    return next;
  });
  emitChange(user);
  return action;
}

/** Removes a single action. Resolves `false` when nothing was removed. */
export async function removeAction(
  username: string,
  id: string,
): Promise<boolean> {
  const user = normalizeUsername(username);
  if (!user) {
    return false;
  }
  const key = outboxKey(user);
  const removed = await withKeyLock(key, async () => {
    let actions: QueuedAction[];
    try {
      actions = await loadActions(key);
    } catch {
      return false;
    }
    const next = actions.filter((action) => action.id !== id);
    if (next.length === actions.length) {
      return false;
    }
    try {
      await AsyncStorage.setItem(key, JSON.stringify(next));
    } catch {
      return false;
    }
    return true;
  });
  if (removed) {
    emitChange(user);
  }
  return removed;
}

/** Merges a patch into a single action. Resolves `null` when not found. */
export async function updateAction(
  username: string,
  id: string,
  patch: QueuedActionPatch,
): Promise<QueuedAction | null> {
  const user = normalizeUsername(username);
  if (!user) {
    return null;
  }
  const key = outboxKey(user);
  const updated = await withKeyLock(key, async () => {
    let actions: QueuedAction[];
    try {
      actions = await loadActions(key);
    } catch {
      return null;
    }
    const index = actions.findIndex((action) => action.id === id);
    if (index < 0) {
      return null;
    }
    const current = actions[index];
    const nextAction: QueuedAction = {
      ...current,
      attempts: patch.attempts ?? current.attempts,
      lastError:
        patch.lastError !== undefined ? patch.lastError : current.lastError,
      status: patch.status ?? current.status,
    };
    const next = [...actions];
    next[index] = nextAction;
    try {
      await AsyncStorage.setItem(key, JSON.stringify(next));
    } catch {
      return null;
    }
    return nextAction;
  });
  if (updated) {
    emitChange(user);
  }
  return updated;
}

/**
 * Drops a user's whole queue. Only for explicit, user-initiated resets — never
 * call this on logout, because queued changes must survive sign-out/sign-in.
 */
export async function clearOutboxForUser(username: string): Promise<void> {
  const user = normalizeUsername(username);
  if (!user) {
    return;
  }
  const key = outboxKey(user);
  await withKeyLock(key, async () => {
    try {
      await AsyncStorage.removeItem(key);
    } catch {
      // Best-effort clear; nothing else to do when storage is unavailable.
    }
  });
  emitChange(user);
}

/** Returns the ISO timestamp of the last clean sync for this user. */
export async function readLastSyncedAt(
  username: string,
): Promise<string | null> {
  const user = normalizeUsername(username);
  if (!user) {
    return null;
  }
  try {
    const value = await AsyncStorage.getItem(lastSyncedKey(user));
    if (!value || Number.isNaN(Date.parse(value))) {
      return null;
    }
    return value;
  } catch {
    return null;
  }
}

/** Persists the ISO timestamp of the last clean sync for this user. */
export async function writeLastSyncedAt(
  username: string,
  isoTimestamp: string,
): Promise<void> {
  const user = normalizeUsername(username);
  if (!user) {
    return;
  }
  await AsyncStorage.setItem(lastSyncedKey(user), isoTimestamp);
}
