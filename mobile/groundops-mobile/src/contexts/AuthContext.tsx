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
import { ApiError, setApiAccessToken } from '../services/api/apiClient';
import { getMobilePermissions } from '../services/api/attendanceService';
import { login as loginRequest } from '../services/api/authService';
import { getProfile } from '../services/api/userService';
import { isOfflineError } from '../services/offline/offlineMutations';
import {
  permissionsCacheKey,
  readCache,
  writeCache,
} from '../services/offline/readCache';
import {
  clearStoredSession,
  readStoredSession,
  saveStoredSession,
} from '../services/storage/authStorage';
import type { AuthSession } from '../types/auth.types';
import type { MobilePermissions } from '../types/attendance.types';

interface AuthContextValue {
  session: AuthSession | null;
  permissions: MobilePermissions | null;
  permissionLoading: boolean;
  permissionError: string | null;
  isInitializing: boolean;
  signIn: (username: string, password: string) => Promise<void>;
  signOut: () => Promise<void>;
  refreshPermissions: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

const EXPIRY_SKEW_MS = 30_000;

function isUsable(session: AuthSession): boolean {
  return session.expiresAt > Date.now() + EXPIRY_SKEW_MS;
}

function isMobilePermissions(value: unknown): value is MobilePermissions {
  if (!value || typeof value !== 'object') {
    return false;
  }
  const candidate = value as Partial<MobilePermissions>;
  return (
    typeof candidate.username === 'string' &&
    typeof candidate.active === 'boolean' &&
    Array.isArray(candidate.permissions)
  );
}

function permissionErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.kind === 'network') {
      return 'Permissions could not be loaded because the local server is unreachable.';
    }
    if (error.kind === 'timeout') {
      return 'Permissions request timed out. Try again.';
    }
    return error.serverMessage || error.message;
  }
  return 'Permissions could not be loaded.';
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<AuthSession | null>(null);
  const [permissions, setPermissions] = useState<MobilePermissions | null>(null);
  const [permissionLoading, setPermissionLoading] = useState(false);
  const [permissionError, setPermissionError] = useState<string | null>(null);
  const [isInitializing, setIsInitializing] = useState(true);
  const signingInRef = useRef(false);
  const generationRef = useRef(0);

  const clearSessionState = useCallback(() => {
    generationRef.current += 1;
    setApiAccessToken(null);
    setSession(null);
    setPermissions(null);
    setPermissionLoading(false);
    setPermissionError(null);
  }, []);

  const loadPermissions = useCallback(
    async (generation: number, username: string) => {
      setPermissionLoading(true);
      setPermissionError(null);
      try {
        const next = await getMobilePermissions();
        if (generation !== generationRef.current) {
          return;
        }
        setPermissions(next);
        const cacheUser = next.username || username;
        if (cacheUser) {
          // Best-effort cache so feature-gated UI works on an offline restart.
          await writeCache(permissionsCacheKey(cacheUser), next);
        }
      } catch (error) {
        if (generation !== generationRef.current) {
          return;
        }
        if (isOfflineError(error)) {
          const cached = username
            ? await readCache<MobilePermissions>(permissionsCacheKey(username))
            : null;
          if (generation !== generationRef.current) {
            return;
          }
          if (isMobilePermissions(cached)) {
            setPermissions(cached);
            setPermissionError(null);
            return;
          }
        }
        setPermissions(null);
        if (error instanceof ApiError && error.status === 401) {
          clearSessionState();
          try {
            await clearStoredSession();
          } catch {
            // The session is already invalidated in memory.
          }
        } else {
          setPermissionError(permissionErrorMessage(error));
        }
      } finally {
        if (generation === generationRef.current) {
          setPermissionLoading(false);
        }
      }
    },
    [clearSessionState],
  );

  useEffect(() => {
    let active = true;

    const restore = async () => {
      try {
        const stored = await readStoredSession();
        if (!active) {
          return;
        }
        if (!stored || !isUsable(stored)) {
          if (stored) {
            try {
              await clearStoredSession();
            } catch {
              // Ignore storage cleanup failures during session initialization.
            }
          }
          return;
        }

        const generation = ++generationRef.current;
        setApiAccessToken(stored.accessToken);
        setSession(stored);
        let activeUsername = stored.username;

        try {
          const profile = await getProfile();
          if (!active || generation !== generationRef.current) {
            return;
          }
          const refreshed: AuthSession = {
            ...stored,
            id: profile.id,
            username: profile.username,
            displayName: profile.displayName,
            role: profile.role,
            roleId: profile.roleId,
            tenantId: profile.tenantId,
            tenantName: profile.tenantName,
          };
          setSession(refreshed);
          activeUsername = refreshed.username;
          try {
            await saveStoredSession(refreshed);
          } catch {
            // The active session remains valid in memory.
          }
        } catch (error) {
          if (error instanceof ApiError && error.status === 401) {
            clearSessionState();
            try {
              await clearStoredSession();
            } catch {
              // Ignore storage cleanup failures during session invalidation.
            }
            return;
          }
        }

        await loadPermissions(generation, activeUsername);
      } finally {
        if (active) {
          setIsInitializing(false);
        }
      }
    };

    void restore();

    return () => {
      active = false;
    };
  }, [clearSessionState, loadPermissions]);

  const signIn = useCallback(
    async (username: string, password: string) => {
      if (signingInRef.current) {
        return;
      }
      signingInRef.current = true;
      generationRef.current += 1;
      const generation = generationRef.current;
      setPermissions(null);
      setPermissionError(null);
      setPermissionLoading(true);
      try {
        const next = await loginRequest({ username, password });
        if (generation !== generationRef.current) {
          return;
        }
        try {
          await saveStoredSession(next);
        } catch {
          // Keep the session active even if the device cannot persist it.
        }
        setApiAccessToken(next.accessToken);
        setSession(next);
        let activeUsername = next.username;

        try {
          const profile = await getProfile();
          if (generation !== generationRef.current) {
            return;
          }
          const refreshed: AuthSession = {
            ...next,
            id: profile.id,
            username: profile.username,
            displayName: profile.displayName,
            role: profile.role,
            roleId: profile.roleId,
            tenantId: profile.tenantId,
            tenantName: profile.tenantName,
          };
          setSession(refreshed);
          activeUsername = refreshed.username;
          try {
            await saveStoredSession(refreshed);
          } catch {
            // The active session remains valid in memory.
          }
        } catch (error) {
          if (error instanceof ApiError && error.status === 401) {
            clearSessionState();
            try {
              await clearStoredSession();
            } catch {
              // Ignore storage cleanup failures during session invalidation.
            }
            return;
          }
        }

        await loadPermissions(generation, activeUsername);
      } finally {
        signingInRef.current = false;
        if (generation === generationRef.current) {
          setPermissionLoading(false);
        }
      }
    },
    [clearSessionState, loadPermissions],
  );

  const signOut = useCallback(async () => {
    clearSessionState();
    try {
      await clearStoredSession();
    } catch {
      // The in-memory session has already been cleared.
    }
  }, [clearSessionState]);

  const refreshPermissions = useCallback(async () => {
    if (!session?.username) {
      return;
    }
    await loadPermissions(generationRef.current, session.username);
  }, [loadPermissions, session?.username]);

  const value = useMemo<AuthContextValue>(
    () => ({
      session,
      permissions,
      permissionLoading,
      permissionError,
      isInitializing,
      signIn,
      signOut,
      refreshPermissions,
    }),
    [
      session,
      permissions,
      permissionLoading,
      permissionError,
      isInitializing,
      signIn,
      signOut,
      refreshPermissions,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider.');
  }
  return context;
}
