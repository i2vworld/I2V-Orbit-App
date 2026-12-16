import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';
import type { AuthSession } from '../../types/auth.types';

const SESSION_KEY = 'groundops.mobile.auth.session.v1';

let webSession: string | null = null;

function isSession(value: unknown): value is AuthSession {
  if (!value || typeof value !== 'object') {
    return false;
  }
  const session = value as Partial<AuthSession>;
  return (
    typeof session.id === 'string' &&
    typeof session.username === 'string' &&
    typeof session.displayName === 'string' &&
    typeof session.role === 'string' &&
    typeof session.accessToken === 'string' &&
    Boolean(session.accessToken) &&
    typeof session.tokenType === 'string' &&
    typeof session.expiresAt === 'number'
  );
}

export async function readStoredSession(): Promise<AuthSession | null> {
  try {
    const raw =
      Platform.OS === 'web'
        ? webSession
        : await SecureStore.getItemAsync(SESSION_KEY);
    if (!raw) {
      return null;
    }
    const parsed: unknown = JSON.parse(raw);
    if (!isSession(parsed)) {
      await clearStoredSession();
      return null;
    }
    return parsed;
  } catch {
    return null;
  }
}

export async function saveStoredSession(session: AuthSession): Promise<void> {
  const raw = JSON.stringify(session);
  if (Platform.OS === 'web') {
    webSession = raw;
    return;
  }
  await SecureStore.setItemAsync(SESSION_KEY, raw);
}

export async function clearStoredSession(): Promise<void> {
  if (Platform.OS === 'web') {
    webSession = null;
    return;
  }
  await SecureStore.deleteItemAsync(SESSION_KEY);
}
