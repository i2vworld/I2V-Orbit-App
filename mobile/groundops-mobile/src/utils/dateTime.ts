const WEEKDAYS = ['SUN', 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT'];
const MONTHS = [
  'JAN',
  'FEB',
  'MAR',
  'APR',
  'MAY',
  'JUN',
  'JUL',
  'AUG',
  'SEP',
  'OCT',
  'NOV',
  'DEC',
];

export interface DeviceDateParts {
  weekday: string;
  day: string;
  month: string;
}

export function getDeviceDateParts(date = new Date()): DeviceDateParts {
  return {
    weekday: WEEKDAYS[date.getDay()] ?? '',
    day: String(date.getDate()),
    month: MONTHS[date.getMonth()] ?? '',
  };
}

/** Format the backend's yyyy-MM-dd date without applying a timezone shift. */
export function formatIsoDate(value: string | null): string {
  if (!value) {
    return '—';
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value.trim());
  if (!match) {
    return value;
  }
  const date = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
  return date.toLocaleDateString('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  });
}

/** Format a legacy dd-MM-yyyy value without shifting the calendar date. */
export function formatLegacyDate(value: string | null): string {
  if (!value) {
    return '—';
  }
  const match = /^(\d{2})-(\d{2})-(\d{4})$/.exec(value.trim());
  if (!match) {
    return value;
  }
  return `${match[1]}-${match[2]}-${match[3]}`;
}