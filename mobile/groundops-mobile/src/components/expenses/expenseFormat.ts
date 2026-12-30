import type { ExpenseActivityInfo, ExpenseDetail } from '../../types/expense.types';

const MONTHS_SHORT = [
  'Jan',
  'Feb',
  'Mar',
  'Apr',
  'May',
  'Jun',
  'Jul',
  'Aug',
  'Sep',
  'Oct',
  'Nov',
  'Dec',
];

const AMOUNT_PATTERN = /^(?:\d+(?:\.\d{0,2})?|\.\d{1,2})$/;

export type ExpenseStatusKind = 'pending' | 'approved' | 'rejected';

/** Formats a rupee amount like the reference screen: `₹100.0`, `₹1,250.5`, `₹99.25`. */
export function formatRupees(value: number | string | null | undefined): string {
  const amount = Number(value);
  const safe = Number.isFinite(amount) ? amount : 0;
  return `₹${safe.toLocaleString('en-IN', {
    minimumFractionDigits: 1,
    maximumFractionDigits: 2,
  })}`;
}

/** Formats a plain amount without the currency symbol, e.g. `500` or `1,000`. */
export function formatPlainAmount(value: number | string | null | undefined): string {
  const amount = Number(value);
  const safe = Number.isFinite(amount) ? amount : 0;
  return safe.toLocaleString('en-IN', { maximumFractionDigits: 2 });
}

export interface IsoDateParts {
  year: number;
  month: number;
  day: number;
}

/** Local (device timezone) calendar date as yyyy-MM-dd. */
export function localTodayIso(now = new Date()): string {
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

/** Parses a strict yyyy-MM-dd calendar date; returns null for invalid dates. */
export function parseIsoDate(value: string): IsoDateParts | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value.trim());
  if (!match) {
    return null;
  }
  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  if (year < 1900 || year > 9999 || month < 1 || month > 12 || day < 1 || day > 31) {
    return null;
  }
  const probe = new Date(Date.UTC(year, month - 1, day));
  if (
    probe.getUTCFullYear() !== year
    || probe.getUTCMonth() !== month - 1
    || probe.getUTCDate() !== day
  ) {
    return null;
  }
  return { year, month, day };
}

function isoDayNumber(parts: IsoDateParts): number {
  return Math.floor(Date.UTC(parts.year, parts.month - 1, parts.day) / 86_400_000);
}

/**
 * Formats yyyy-MM-dd, dd-MM-yyyy, dd/MM/yyyy and ISO date-time values as `MMM D, YYYY`
 * (e.g. `Nov 29, 2025`) without shifting calendar dates across timezones.
 */
export function formatDisplayDate(value: string | null | undefined): string {
  const raw = (value ?? '').trim();
  if (!raw) {
    return '';
  }
  const iso = parseIsoDate(raw);
  if (iso) {
    return `${MONTHS_SHORT[iso.month - 1]} ${iso.day}, ${iso.year}`;
  }
  const legacy = /^(\d{1,2})[-/](\d{1,2})[-/](\d{4})$/.exec(raw);
  if (legacy) {
    const day = Number(legacy[1]);
    const month = Number(legacy[2]);
    const year = Number(legacy[3]);
    if (month >= 1 && month <= 12 && day >= 1 && day <= 31) {
      return `${MONTHS_SHORT[month - 1]} ${day}, ${year}`;
    }
  }
  const isoDateTime = /^(\d{4})-(\d{2})-(\d{2})[T ]/.exec(raw);
  if (isoDateTime) {
    const year = Number(isoDateTime[1]);
    const month = Number(isoDateTime[2]);
    const day = Number(isoDateTime[3]);
    if (month >= 1 && month <= 12 && day >= 1 && day <= 31) {
      return `${MONTHS_SHORT[month - 1]} ${day}, ${year}`;
    }
  }
  const parsed = new Date(raw);
  if (!Number.isNaN(parsed.getTime())) {
    return `${MONTHS_SHORT[parsed.getMonth()]} ${parsed.getDate()}, ${parsed.getFullYear()}`;
  }
  return raw;
}

function acresLabel(value: number | string | null | undefined): string {
  if (value === null || value === undefined) {
    return '';
  }
  const text = String(value).trim();
  if (!text) {
    return '';
  }
  const numeric = Number(text);
  if (Number.isFinite(numeric) && numeric > 0) {
    const formatted = String(Math.round(numeric * 100) / 100);
    return `${formatted} ${formatted === '1' ? 'acre' : 'acres'}`;
  }
  return /\bacre/i.test(text) ? text : `${text} acres`;
}

/** `MAIZE , 2 acres` style line for the activity card. */
export function formatCropAcres(activity: ExpenseActivityInfo | null | undefined): string {
  if (!activity) {
    return '';
  }
  const parts: string[] = [];
  const crop = (activity.crop ?? '').trim();
  if (crop) {
    parts.push(crop);
  }
  const acres = acresLabel(activity.acres);
  if (acres) {
    parts.push(acres);
  }
  return parts.join(' , ');
}

/** Secondary line for the linked-activity card in Add/Edit Expense. */
export function formatActivitySummary(activity: ExpenseActivityInfo | null | undefined): string {
  if (!activity) {
    return '';
  }
  const parts: string[] = [];
  const crop = (activity.crop ?? '').trim();
  const acres = acresLabel(activity.acres);
  if (crop && acres) {
    parts.push(`${crop}, ${acres}`);
  } else if (crop) {
    parts.push(crop);
  } else if (acres) {
    parts.push(acres);
  }
  const date = formatDisplayDate(activity.date);
  if (date) {
    parts.push(date);
  }
  const village = (activity.village ?? '').trim();
  if (village) {
    parts.push(village);
  }
  return parts.join(' · ');
}

/** Unique bill proof paths across the claim and its items (top-level proofs first). */
export function collectExpenseProofs(detail: ExpenseDetail | null | undefined): string[] {
  if (!detail) {
    return [];
  }
  const seen = new Set<string>();
  const list: string[] = [];
  const add = (value: unknown) => {
    if (typeof value !== 'string') {
      return;
    }
    const proof = value.trim();
    if (!proof || seen.has(proof)) {
      return;
    }
    seen.add(proof);
    list.push(proof);
  };
  (detail.proofs ?? []).forEach(add);
  (detail.items ?? []).forEach((item) => {
    (item?.proofs ?? []).forEach(add);
  });
  return list;
}

export function expenseStatusKind(
  status: string | null | undefined,
  statusLabel?: string | null,
): ExpenseStatusKind {
  const code = (status ?? '').trim();
  if (code === '1') {
    return 'approved';
  }
  if (code === '2') {
    return 'rejected';
  }
  if (code === '0') {
    return 'pending';
  }
  const label = (statusLabel ?? '').trim().toLowerCase();
  if (label.includes('reject')) {
    return 'rejected';
  }
  if (label.includes('approv')) {
    return 'approved';
  }
  return 'pending';
}

export function statusLabelFor(
  detail: Pick<ExpenseDetail, 'status' | 'statusLabel'>,
): string {
  const label = (detail.statusLabel ?? '').trim();
  if (label) {
    return label;
  }
  const kind = expenseStatusKind(detail.status, detail.statusLabel);
  if (kind === 'approved') {
    return 'Approved';
  }
  if (kind === 'rejected') {
    return 'Rejected';
  }
  return 'Pending';
}

/** Parses a positive amount with at most 2 decimals; returns null when invalid. */
export function parsePositiveAmount(value: string): number | null {
  const text = value.trim();
  if (!text || !AMOUNT_PATTERN.test(text)) {
    return null;
  }
  const amount = Number(text);
  if (!Number.isFinite(amount) || amount <= 0) {
    return null;
  }
  return Math.round(amount * 100) / 100;
}

export function formatAmountInput(value: number | string | null | undefined): string {
  const amount = Number(value);
  if (!Number.isFinite(amount) || amount <= 0) {
    return '';
  }
  return String(Math.round(amount * 100) / 100);
}

/** Returns an error message when the expense date is invalid or outside the add window. */
export function validateExpenseDate(
  value: string,
  addWindowDays: number,
  now = new Date(),
): string | null {
  const trimmed = value.trim();
  if (!trimmed) {
    return 'Enter the expense date as YYYY-MM-DD.';
  }
  const date = parseIsoDate(trimmed);
  if (!date) {
    return 'Enter a valid expense date as YYYY-MM-DD.';
  }
  const today = parseIsoDate(localTodayIso(now));
  if (!today) {
    return null;
  }
  const diff = isoDayNumber(today) - isoDayNumber(date);
  if (diff < 0) {
    return 'Expense date cannot be in the future.';
  }
  const windowDays = Number.isFinite(addWindowDays)
    ? Math.max(0, Math.floor(addWindowDays))
    : 0;
  if (windowDays === 0 && diff > 0) {
    return 'Expense date must be today.';
  }
  if (diff > windowDays) {
    return `Expense date must be within the last ${windowDays} ${windowDays === 1 ? 'day' : 'days'}.`;
  }
  return null;
}
