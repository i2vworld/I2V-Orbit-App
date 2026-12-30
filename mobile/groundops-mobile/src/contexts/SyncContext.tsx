import NetInfo, { type NetInfoState } from '@react-native-community/netinfo';
import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import {
  normalizeUsername,
  readLastSyncedAt,
  readOutboxCounts,
  subscribeToOutboxChanges,
  writeLastSyncedAt,
  type OutboxCounts,
} from '../services/offline/outboxStorage';
import { syncOutbox, type SyncSummary } from '../services/offline/syncEngine';
import { useAuth } from './AuthContext';
import { useToast } from './ToastContext';

export interface SyncContextValue {
  /** False only when NetInfo positively reports no connection. */
  online: boolean;
  pendingCount: number;
  failedCount: number;
  syncing: boolean;
  lastSyncedAt: string | null;
  lastSyncSummary: { synced: number; failed: number } | null;
  /** Latest error reported by a failed queued action, if any. */
  lastFailedError: string | null;
  /** Increments whenever a sync pass uploads at least one queued action. */
  syncRevision: number;
  /** Runs a user-initiated sync (also retries previously failed actions). */
  syncNow: () => Promise<SyncSummary>;
  refreshCounts: () => Promise<void>;
}

const SyncContext = createContext<SyncContextValue | null>(null);

const EMPTY_COUNTS: OutboxCounts = { pending: 0, failed: 0, lastError: null };

/** Battery-friendly retry cadence while online with queued changes. */
const POLL_INTERVAL_MS = 30_000;

function emptySummary(): SyncSummary {
  return { synced: 0, failed: 0, remaining: 0, stoppedOffline: false };
}

function isOnlineState(state: NetInfoState): boolean {
  // `isInternetReachable` can stay null on some networks/platforms; trust
  // `isConnected` in that case, and stay offline only on an explicit false.
  return state.isConnected !== false && state.isInternetReachable !== false;
}

function pluralChanges(count: number): string {
  return `${count} offline change${count === 1 ? '' : 's'}`;
}

export function SyncProvider({ children }: { children: ReactNode }) {
  const { session } = useAuth();
  const { showError, showSuccess } = useToast();
  const username = normalizeUsername(session?.username ?? '');

  const [online, setOnline] = useState(true);
  const [counts, setCounts] = useState<OutboxCounts>(EMPTY_COUNTS);
  const [syncing, setSyncing] = useState(false);
  const [lastSyncedAt, setLastSyncedAt] = useState<string | null>(null);
  const [lastSyncSummary, setLastSyncSummary] = useState<{
    synced: number;
    failed: number;
  } | null>(null);
  const [syncRevision, setSyncRevision] = useState(0);

  // Latest-value refs so long-lived listeners never act on stale closures.
  const usernameRef = useRef(username);
  usernameRef.current = username;
  const onlineRef = useRef(online);
  onlineRef.current = online;
  const countsRef = useRef(counts);
  countsRef.current = counts;
  const syncingRef = useRef(false);
  const countsSeqRef = useRef(0);

  const refreshCounts = useCallback(async (): Promise<void> => {
    const user = usernameRef.current;
    const seq = ++countsSeqRef.current;
    if (!user) {
      setCounts(EMPTY_COUNTS);
      return;
    }
    const next = await readOutboxCounts(user);
    // Drop results that were overtaken by a newer refresh or a user switch.
    if (seq !== countsSeqRef.current || usernameRef.current !== user) {
      return;
    }
    setCounts(next);
  }, []);

  const runSync = useCallback(
    async (options: {
      retryFailed: boolean;
      manual: boolean;
    }): Promise<SyncSummary> => {
      const user = usernameRef.current;
      if (!user) {
        return emptySummary();
      }
      if (!onlineRef.current) {
        return {
          synced: 0,
          failed: 0,
          remaining: countsRef.current.pending,
          stoppedOffline: true,
        };
      }
      if (syncingRef.current) {
        // A pass is already running: join it instead of starting a second one.
        return syncOutbox(user, { retryFailed: options.retryFailed });
      }

      syncingRef.current = true;
      setSyncing(true);
      try {
        const summary = await syncOutbox(user, {
          retryFailed: options.retryFailed,
        });
        if (usernameRef.current !== user) {
          return summary;
        }
        const nextCounts = await readOutboxCounts(user);
        if (usernameRef.current !== user) {
          return summary;
        }
        countsSeqRef.current += 1;
        setCounts(nextCounts);

        if (summary.synced > 0 || summary.failed > 0) {
          setLastSyncSummary({
            synced: summary.synced,
            failed: summary.failed,
          });
        }
        if (summary.synced > 0 || !summary.stoppedOffline) {
          const syncedAt = new Date().toISOString();
          setLastSyncedAt(syncedAt);
          void writeLastSyncedAt(user, syncedAt).catch(() => undefined);
        }
        if (summary.synced > 0) {
          setSyncRevision((value) => value + 1);
          showSuccess(`Synced ${pluralChanges(summary.synced)}.`);
        }
        if (summary.failed > 0) {
          showError(
            `${pluralChanges(summary.failed)} could not be synced. Tap the cloud icon for details.`,
            'Sync failed',
          );
        } else if (
          options.manual &&
          summary.stoppedOffline &&
          summary.synced === 0
        ) {
          showError(
            'Could not reach the GroundOps server. Your changes are still saved and will sync automatically.',
            'Still offline',
          );
        }
        return summary;
      } catch {
        // syncOutbox is designed never to reject; never surface uncaught errors.
        return {
          synced: 0,
          failed: 0,
          remaining: countsRef.current.pending,
          stoppedOffline: false,
        };
      } finally {
        syncingRef.current = false;
        setSyncing(false);
      }
    },
    [showError, showSuccess],
  );

  /** Refreshes counts, then auto-syncs pending work when online. */
  const autoSyncIfPending = useCallback(async (): Promise<void> => {
    const user = usernameRef.current;
    if (!user || !onlineRef.current) {
      return;
    }
    const snapshot = await readOutboxCounts(user);
    if (usernameRef.current !== user) {
      return;
    }
    countsSeqRef.current += 1;
    setCounts(snapshot);
    if (snapshot.pending > 0) {
      await runSync({ retryFailed: false, manual: false });
    }
  }, [runSync]);

  // Track connectivity. Defaults to online when NetInfo is unavailable (web).
  useEffect(() => {
    let unsubscribe: (() => void) | null = null;
    try {
      unsubscribe = NetInfo.addEventListener((state) => {
        const nextOnline = isOnlineState(state);
        const wasOnline = onlineRef.current;
        onlineRef.current = nextOnline;
        setOnline(nextOnline);
        if (nextOnline && !wasOnline) {
          void autoSyncIfPending();
        }
      });
    } catch {
      onlineRef.current = true;
      setOnline(true);
    }
    return () => {
      if (unsubscribe) {
        try {
          unsubscribe();
        } catch {
          // Ignore native listener teardown failures.
        }
      }
    };
  }, [autoSyncIfPending]);

  // Load persisted counts + last sync time on login, and auto-sync on app start.
  useEffect(() => {
    countsSeqRef.current += 1;
    setCounts(EMPTY_COUNTS);
    setLastSyncSummary(null);
    setLastSyncedAt(null);
    if (!username) {
      return undefined;
    }
    let active = true;
    void (async () => {
      const [storedCounts, storedLastSyncedAt] = await Promise.all([
        readOutboxCounts(username),
        readLastSyncedAt(username),
      ]);
      if (!active || usernameRef.current !== username) {
        return;
      }
      setCounts(storedCounts);
      setLastSyncedAt(storedLastSyncedAt);
      if (onlineRef.current && storedCounts.pending > 0) {
        await runSync({ retryFailed: false, manual: false });
      }
    })();
    return () => {
      active = false;
    };
  }, [runSync, username]);

  // Any enqueue/sync write refreshes the badges right away.
  useEffect(() => {
    return subscribeToOutboxChanges((changedUser) => {
      if (changedUser === usernameRef.current) {
        void refreshCounts();
      }
    });
  }, [refreshCounts]);

  // While online with pending work, retry every 30s (e.g. server was briefly
  // unreachable even though the device still reports connectivity).
  useEffect(() => {
    if (!online || !username || counts.pending === 0) {
      return undefined;
    }
    const timer = setInterval(() => {
      if (!onlineRef.current || !usernameRef.current || syncingRef.current) {
        return;
      }
      void runSync({ retryFailed: false, manual: false });
    }, POLL_INTERVAL_MS);
    return () => clearInterval(timer);
  }, [counts.pending, online, runSync, username]);

  const syncNow = useCallback(async (): Promise<SyncSummary> => {
    return runSync({ retryFailed: true, manual: true });
  }, [runSync]);

  const value = useMemo<SyncContextValue>(
    () => ({
      online,
      pendingCount: counts.pending,
      failedCount: counts.failed,
      syncing,
      lastSyncedAt,
      lastSyncSummary,
      lastFailedError: counts.lastError,
      syncRevision,
      syncNow,
      refreshCounts,
    }),
    [
      counts.failed,
      counts.lastError,
      counts.pending,
      lastSyncedAt,
      lastSyncSummary,
      online,
      refreshCounts,
      syncNow,
      syncRevision,
      syncing,
    ],
  );

  return <SyncContext.Provider value={value}>{children}</SyncContext.Provider>;
}

export function useSync(): SyncContextValue {
  const context = useContext(SyncContext);
  if (!context) {
    throw new Error('useSync must be used inside SyncProvider.');
  }
  return context;
}
