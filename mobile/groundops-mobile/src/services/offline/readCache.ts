import AsyncStorage from '@react-native-async-storage/async-storage';
import { isOfflineError } from './offlineMutations';

/**
 * AsyncStorage-backed read cache used as an offline fallback for screens.
 *
 * Entries are plain JSON values under caller-provided keys (scoped by
 * lowercased username where relevant). Every helper is corrupt-safe and
 * best-effort: storage failures never break online requests.
 */

const CACHE_PREFIX = 'groundops.cache';

function normalizeUser(username: string): string {
  return (username ?? '').trim().toLowerCase();
}

export function attendanceTodayCacheKey(username: string): string {
  return `${CACHE_PREFIX}.attendance.today.v1.${normalizeUser(username)}`;
}

export function expensesCacheKey(tab: string, username: string): string {
  return `${CACHE_PREFIX}.expenses.${tab}.v1.${normalizeUser(username)}`;
}

export function demosCacheKey(source: string, username: string): string {
  return `${CACHE_PREFIX}.demos.${source}.v1.${normalizeUser(username)}`;
}

export function permissionsCacheKey(username: string): string {
  return `${CACHE_PREFIX}.permissions.v1.${normalizeUser(username)}`;
}

/** Reads a cached JSON value. Missing, corrupt, or unreadable entries resolve `null`. */
export async function readCache<T>(key: string): Promise<T | null> {
  if (!key) {
    return null;
  }
  try {
    const raw = await AsyncStorage.getItem(key);
    if (!raw) {
      return null;
    }
    const parsed: unknown = JSON.parse(raw);
    if (parsed === null || parsed === undefined) {
      return null;
    }
    return parsed as T;
  } catch {
    return null;
  }
}

/** Persists a JSON value. Storage failures are swallowed (cache is best-effort). */
export async function writeCache<T>(key: string, value: T): Promise<void> {
  if (!key) {
    return;
  }
  try {
    const serialized = JSON.stringify(value);
    if (serialized === undefined) {
      return;
    }
    await AsyncStorage.setItem(key, serialized);
  } catch {
    // Cache writes must never break the online flow that produced the value.
  }
}

/** Removes a cached value. Storage failures are swallowed. */
export async function removeCache(key: string): Promise<void> {
  if (!key) {
    return;
  }
  try {
    await AsyncStorage.removeItem(key);
  } catch {
    // Cache removals are best-effort.
  }
}

/**
 * Runs `fetcher` and caches a successful result. When the request never
 * reached the server (network/timeout) and a cached value exists, returns the
 * cached value instead; otherwise rethrows (including when no cache exists).
 */
export async function cachedOrFetch<T>(
  key: string,
  fetcher: () => Promise<T>,
): Promise<T> {
  try {
    const fresh = await fetcher();
    await writeCache(key, fresh);
    return fresh;
  } catch (error) {
    if (!isOfflineError(error)) {
      throw error;
    }
    const cached = await readCache<T>(key);
    if (cached !== null) {
      return cached;
    }
    throw error;
  }
}
