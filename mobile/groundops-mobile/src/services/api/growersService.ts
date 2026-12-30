import type { GrowerListResponse, GrowerRecord } from '../../types/growers.types';
import { apiClient } from './apiClient';

const BASE = '/mobile/growers';

function asText(value: unknown): string | null {
  if (typeof value !== 'string') {
    return null;
  }
  const trimmed = value.trim();
  return trimmed ? trimmed : null;
}

function normalizeGrower(raw: unknown, index: number): GrowerRecord {
  const item = raw && typeof raw === 'object' ? (raw as Record<string, unknown>) : {};
  const rawId = item.id;
  const id =
    typeof rawId === 'string' && rawId.trim()
      ? rawId.trim()
      : typeof rawId === 'number'
        ? String(rawId)
        : `grower-${index}`;
  const demoCount = Number(item.demoCount);
  return {
    id,
    name: typeof item.name === 'string' ? item.name.trim() : '',
    mobile: asText(item.mobile),
    village: asText(item.village),
    crop: asText(item.crop),
    brand: asText(item.brand),
    demoCount: Number.isFinite(demoCount) && demoCount > 0 ? Math.floor(demoCount) : 0,
    lastDemoDate: asText(item.lastDemoDate),
  };
}

/** Loads growers visible to the signed-in user, optionally filtered by a search term. */
export async function getGrowers(search = ''): Promise<GrowerListResponse> {
  const trimmed = search.trim();
  const response = await apiClient.get<unknown>(BASE, {
    params: {
      limit: 100,
      ...(trimmed ? { search: trimmed } : {}),
    },
  });
  const payload = response.data;
  const content =
    payload &&
    typeof payload === 'object' &&
    Array.isArray((payload as { content?: unknown }).content)
      ? ((payload as { content: unknown[] }).content)
      : [];
  return { content: content.map(normalizeGrower) };
}
