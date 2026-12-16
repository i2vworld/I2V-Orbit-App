import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';

export interface PendingExpensePrompt {
  username: string;
  activityId: string;
  activityName: string;
  activityCategory: string;
  createdAt: string;
}

const KEY_PREFIX = 'groundops.mobile.pendingExpensePrompt.v1';

function storageKey(username: string): string {
  return `${KEY_PREFIX}.${username.trim().toLowerCase()}`;
}

function isPendingPrompt(value: unknown): value is PendingExpensePrompt {
  if (!value || typeof value !== 'object') {
    return false;
  }
  const item = value as Partial<PendingExpensePrompt>;
  return (
    typeof item.username === 'string' && item.username.trim().length > 0 &&
    typeof item.activityId === 'string' && item.activityId.trim().length > 0 &&
    typeof item.activityName === 'string' && item.activityName.trim().length > 0 &&
    typeof item.activityCategory === 'string' && item.activityCategory.trim().length > 0 &&
    typeof item.createdAt === 'string'
  );
}

export async function savePendingExpensePrompt(prompt: PendingExpensePrompt): Promise<void> {
  const key = storageKey(prompt.username);
  const raw = JSON.stringify(prompt);
  if (Platform.OS === 'web') {
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem(key, raw);
    }
    return;
  }
  await SecureStore.setItemAsync(key, raw);
}

export async function readPendingExpensePrompt(username: string): Promise<PendingExpensePrompt | null> {
  if (!username.trim()) {
    return null;
  }
  const key = storageKey(username);
  let raw: string | null = null;
  try {
    raw = Platform.OS === 'web'
      ? (typeof localStorage !== 'undefined' ? localStorage.getItem(key) : null)
      : await SecureStore.getItemAsync(key);
  } catch {
    return null;
  }
  if (!raw) {
    return null;
  }
  try {
    const parsed: unknown = JSON.parse(raw);
    if (!isPendingPrompt(parsed) || parsed.username.trim().toLowerCase() !== username.trim().toLowerCase()) {
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

export async function clearPendingExpensePrompt(username: string): Promise<void> {
  if (!username.trim()) {
    return;
  }
  const key = storageKey(username);
  if (Platform.OS === 'web') {
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(key);
    }
    return;
  }
  await SecureStore.deleteItemAsync(key);
}
