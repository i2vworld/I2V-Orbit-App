import * as Location from 'expo-location';
import { Platform } from 'react-native';
import type {
  CaptureAddressStatus,
  PhotoCaptureMetadata,
} from '../../types/workspace.types';

export const MAX_GPS_ACCURACY_METERS = 50;
export const MAX_GPS_FIX_AGE_MS = 15000;
export const MAX_CAPTURE_GPS_GAP_MS = 120000;
export const GPS_CLOCK_SKEW_MS = 5000;
export const MAX_GPS_ATTEMPTS = 3;
export const LOCATION_TIMEOUT_MS = 25000;
export const GEOCODE_TIMEOUT_MS = 6000;
export const MAX_STAMP_DIMENSION = 1600;
export const WATERMARK_VERSION = 1;
export const PROCESSING_OVERLAY_TITLE = 'Processing photo...';
export const PROCESSING_OVERLAY_SUBTITLE = 'Stamping location & time';

export type PhotoCaptureStage =
  | 'processing-location'
  | 'processing-timestamp'
  | 'stamping-image';

export type PhotoCaptureErrorCode =
  | 'LOCATION_PERMISSION_DENIED'
  | 'LOCATION_DISABLED'
  | 'LOCATION_TIMEOUT'
  | 'LOCATION_ACCURACY'
  | 'LOCATION_STALE'
  | 'LOCATION_MOCKED'
  | 'LOCATION_UNAVAILABLE'
  | 'CAPTURE_EXPIRED'
  | 'CAPTURE_INVALID'
  | 'STAMP_FAILED';

export class PhotoCaptureError extends Error {
  readonly code: PhotoCaptureErrorCode;

  constructor(code: PhotoCaptureErrorCode, message: string) {
    super(message);
    this.name = 'PhotoCaptureError';
    this.code = code;
  }
}

export interface PendingPhotoCapture {
  originalUri: string;
  originalFileName: string;
  originalMimeType: string;
  originalWidth: number;
  originalHeight: number;
  originalSize?: number;
  capturedAtMs: number;
}

export interface ValidatedGpsLocation {
  latitude: number;
  longitude: number;
  accuracyMeters: number;
  gpsAcquiredAtMs: number;
}

interface TimestampMetadata {
  timeZone: string;
  timeZoneOffsetMinutes: number;
  utcOffset: string;
  localDate: string;
  localTime: string;
}

interface AddressMetadata {
  address: string | null;
  addressStatus: CaptureAddressStatus;
  geocodedAt: string | null;
}

interface GeocodedAddressLike {
  formattedAddress?: string | null;
  name?: string | null;
  streetNumber?: string | null;
  street?: string | null;
  district?: string | null;
  subregion?: string | null;
  city?: string | null;
  region?: string | null;
  postalCode?: string | null;
  country?: string | null;
}

function delay(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function withTimeout<T>(promise: Promise<T>, ms: number, onTimeout: () => Error): Promise<T> {
  return new Promise<T>((resolve, reject) => {
    const timer = setTimeout(() => reject(onTimeout()), ms);
    promise.then(
      (value) => {
        clearTimeout(timer);
        resolve(value);
      },
      (error) => {
        clearTimeout(timer);
        reject(error);
      },
    );
  });
}

export function toPhotoCaptureError(error: unknown, fallbackCode: PhotoCaptureErrorCode): PhotoCaptureError {
  if (error instanceof PhotoCaptureError) {
    return error;
  }
  return new PhotoCaptureError(fallbackCode, 'Photo processing failed. Retry processing.');
}

function permissionDenied(canAskAgain: boolean): PhotoCaptureError {
  return new PhotoCaptureError(
    'LOCATION_PERMISSION_DENIED',
    canAskAgain
      ? 'Location permission is required to stamp photos. Allow location access and retry.'
      : 'Location permission is blocked. Enable location access in app settings and retry.',
  );
}

export async function ensureLocationAccess(): Promise<void> {
  try {
    const existing = await Location.getForegroundPermissionsAsync();
    let granted = existing.status === 'granted' && existing.granted !== false;
    if (!granted) {
      const requested = await Location.requestForegroundPermissionsAsync();
      granted = requested.status === 'granted' && requested.granted !== false;
      if (!granted) {
        throw permissionDenied(requested.canAskAgain !== false);
      }
    }
    const servicesEnabled = await Location.hasServicesEnabledAsync();
    if (!servicesEnabled) {
      throw new PhotoCaptureError(
        'LOCATION_DISABLED',
        'Location services are off. Turn on GPS and retry.',
      );
    }
  } catch (error) {
    if (error instanceof PhotoCaptureError) {
      throw error;
    }
    if (Platform.OS === 'web') {
      const message = error instanceof Error ? error.message : String(error);
      if (/unavailability|not available/i.test(message)) {
        return;
      }
    }
    throw new PhotoCaptureError(
      'LOCATION_PERMISSION_DENIED',
      'Location access could not be verified. Allow location permission and retry.',
    );
  }
}

function positionError(error: unknown): PhotoCaptureError {
  const code = (error as { code?: unknown } | null)?.code;
  const message = error instanceof Error ? error.message : String(error);
  if (code === 1 || /permission|denied|not allowed/i.test(message)) {
    return new PhotoCaptureError(
      'LOCATION_PERMISSION_DENIED',
      'Location permission is required to stamp photos. Allow location access and retry.',
    );
  }
  if (code === 3 || /timeout|timed out/i.test(message)) {
    return new PhotoCaptureError(
      'LOCATION_TIMEOUT',
      'GPS timed out while finding your current location. Move to an open area and retry.',
    );
  }
  return new PhotoCaptureError(
    'LOCATION_UNAVAILABLE',
    'Current GPS location could not be obtained. Check that GPS is on and retry.',
  );
}

export async function acquireFreshGps(capturedAtMs: number): Promise<ValidatedGpsLocation> {
  if (!Number.isFinite(capturedAtMs) || Date.now() - capturedAtMs > MAX_CAPTURE_GPS_GAP_MS) {
    throw new PhotoCaptureError(
      'CAPTURE_EXPIRED',
      'This photo is too old to pair with a fresh GPS fix. Remove it and retake the photo.',
    );
  }

  let lastError: PhotoCaptureError | null = null;
  const requestOptions: Location.LocationOptions & { maximumAge?: number } = {
    accuracy: Location.Accuracy.High,
    mayShowUserSettingsDialog: true,
    maximumAge: 0,
  };

  for (let attempt = 0; attempt < MAX_GPS_ATTEMPTS; attempt += 1) {
    try {
      const position = await withTimeout(
        Location.getCurrentPositionAsync(requestOptions),
        LOCATION_TIMEOUT_MS,
        () => new PhotoCaptureError(
          'LOCATION_TIMEOUT',
          'GPS timed out while finding your current location. Move to an open area and retry.',
        ),
      );

      if (position.mocked === true) {
        throw new PhotoCaptureError(
          'LOCATION_MOCKED',
          'Mock location is enabled on this device. Turn it off to capture a verified photo location.',
        );
      }

      const latitude = position.coords.latitude;
      const longitude = position.coords.longitude;
      const accuracy = position.coords.accuracy;
      const gpsAcquiredAtMs = Number(position.timestamp);

      if (
        !Number.isFinite(latitude)
        || !Number.isFinite(longitude)
        || Math.abs(latitude) > 90
        || Math.abs(longitude) > 180
        || (latitude === 0 && longitude === 0)
      ) {
        lastError = new PhotoCaptureError(
          'LOCATION_UNAVAILABLE',
          'GPS returned an invalid coordinate. Move to an open area and retry.',
        );
      } else if (accuracy == null || !Number.isFinite(accuracy) || accuracy <= 0) {
        lastError = new PhotoCaptureError(
          'LOCATION_ACCURACY',
          'GPS accuracy is unavailable. Wait for a stronger GPS fix and retry.',
        );
      } else if (accuracy > MAX_GPS_ACCURACY_METERS) {
        lastError = new PhotoCaptureError(
          'LOCATION_ACCURACY',
          `GPS accuracy is too low (±${Math.round(accuracy)} m; need ${MAX_GPS_ACCURACY_METERS} m or better). Move to an open area and retry.`,
        );
      } else if (!Number.isFinite(gpsAcquiredAtMs) || gpsAcquiredAtMs <= 0) {
        lastError = new PhotoCaptureError(
          'LOCATION_STALE',
          'GPS did not return a valid fix time. Wait for a fresh fix and retry.',
        );
      } else if (Date.now() - gpsAcquiredAtMs > MAX_GPS_FIX_AGE_MS) {
        lastError = new PhotoCaptureError(
          'LOCATION_STALE',
          'GPS returned an old location reading. Wait for a fresh fix and retry.',
        );
      } else if (gpsAcquiredAtMs - capturedAtMs < -GPS_CLOCK_SKEW_MS) {
        lastError = new PhotoCaptureError(
          'LOCATION_STALE',
          'GPS reading is older than the photo. Wait for a fresh fix and retry.',
        );
      } else if (gpsAcquiredAtMs - capturedAtMs > MAX_CAPTURE_GPS_GAP_MS) {
        lastError = new PhotoCaptureError(
          'CAPTURE_EXPIRED',
          'This photo is too old to pair with a current GPS fix. Remove it and retake the photo.',
        );
      } else {
        return {
          latitude,
          longitude,
          accuracyMeters: accuracy,
          gpsAcquiredAtMs,
        };
      }
    } catch (error) {
      const captureError = error instanceof PhotoCaptureError
        ? error
        : positionError(error);
      if (
        captureError.code === 'LOCATION_MOCKED'
        || captureError.code === 'CAPTURE_EXPIRED'
        || captureError.code === 'LOCATION_PERMISSION_DENIED'
      ) {
        throw captureError;
      }
      lastError = captureError;
    }

    if (attempt < MAX_GPS_ATTEMPTS - 1) {
      await delay(400);
    }
  }

  throw lastError ?? new PhotoCaptureError(
    'LOCATION_UNAVAILABLE',
    'Current GPS location could not be obtained. Check that GPS is on and retry.',
  );
}

export function formatGeocodedAddress(address: GeocodedAddressLike | null | undefined): string | null {
  if (!address) {
    return null;
  }
  const formatted = (address.formattedAddress ?? '').trim();
  if (formatted) {
    return formatted.slice(0, 400);
  }
  const parts: string[] = [];
  const add = (value: string | null | undefined) => {
    const cleaned = (value ?? '').trim();
    if (cleaned && !parts.some((part) => part.toLowerCase() === cleaned.toLowerCase())) {
      parts.push(cleaned);
    }
  };
  add(address.name);
  add([address.streetNumber, address.street].filter(Boolean).join(' '));
  add(address.district || address.subregion);
  add(address.city);
  add(address.region);
  add(address.postalCode);
  add(address.country);
  const joined = parts.join(', ').trim();
  return joined ? joined.slice(0, 400) : null;
}

export async function resolveAddress(
  latitude: number,
  longitude: number,
): Promise<AddressMetadata> {
  if (Platform.OS === 'web') {
    return { address: null, addressStatus: 'UNAVAILABLE', geocodedAt: null };
  }
  try {
    const results = await withTimeout(
      Location.reverseGeocodeAsync({ latitude, longitude }),
      GEOCODE_TIMEOUT_MS,
      () => new Error('Reverse geocoding timed out.'),
    );
    const formatted = formatGeocodedAddress(results?.[0]);
    if (formatted) {
      return {
        address: formatted,
        addressStatus: 'RESOLVED',
        geocodedAt: new Date().toISOString(),
      };
    }
    return { address: null, addressStatus: 'UNAVAILABLE', geocodedAt: null };
  } catch {
    return { address: null, addressStatus: 'FAILED', geocodedAt: null };
  }
}

export function formatUtcOffset(offsetMinutes: number): string {
  const sign = offsetMinutes >= 0 ? '+' : '-';
  const absolute = Math.abs(Math.round(offsetMinutes));
  const hours = String(Math.floor(absolute / 60)).padStart(2, '0');
  const minutes = String(absolute % 60).padStart(2, '0');
  return `${sign}${hours}:${minutes}`;
}

function resolveTimeZone(): string {
  try {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || '';
  } catch {
    return '';
  }
}

function timeZoneAbbreviation(date: Date, timeZone: string, offsetMinutes: number): string {
  if (offsetMinutes === 330) {
    return 'IST';
  }
  try {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone: timeZone || undefined,
      timeZoneName: 'short',
    }).formatToParts(date);
    const name = parts.find((part) => part.type === 'timeZoneName')?.value?.trim();
    if (name && !/^(GMT|UTC)[+-]?/i.test(name)) {
      return name;
    }
  } catch {
    // Fall through to numeric UTC offset.
  }
  return offsetMinutes === 0 ? 'UTC' : `UTC${formatUtcOffset(offsetMinutes)}`;
}

const FALLBACK_MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

function localDateParts(date: Date, timeZone: string): { day: string; month: string; year: string } {
  try {
    const parts = new Intl.DateTimeFormat('en-GB', {
      timeZone: timeZone || undefined,
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    }).formatToParts(date);
    const lookup = (type: string) => parts.find((part) => part.type === type)?.value ?? '';
    const day = lookup('day');
    const month = lookup('month');
    const year = lookup('year');
    if (day && month && year) {
      return { day, month, year };
    }
  } catch {
    // Fall through to the device-local fallback.
  }
  return {
    day: String(date.getDate()).padStart(2, '0'),
    month: FALLBACK_MONTHS[date.getMonth()],
    year: String(date.getFullYear()),
  };
}

function localTimeParts(date: Date, timeZone: string): { hour: string; minute: string; dayPeriod: string } {
  try {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone: timeZone || undefined,
      hour: '2-digit',
      minute: '2-digit',
      hour12: true,
    }).formatToParts(date);
    const lookup = (type: string) => parts.find((part) => part.type === type)?.value ?? '';
    const hour = lookup('hour').padStart(2, '0');
    const minute = lookup('minute').padStart(2, '0');
    const dayPeriod = lookup('dayPeriod').toUpperCase();
    if (hour && minute && dayPeriod) {
      return { hour, minute, dayPeriod };
    }
  } catch {
    // Fall through to the device-local fallback.
  }
  const hours24 = date.getHours();
  const dayPeriod = hours24 >= 12 ? 'PM' : 'AM';
  const hours12 = hours24 % 12 === 0 ? 12 : hours24 % 12;
  return {
    hour: String(hours12).padStart(2, '0'),
    minute: String(date.getMinutes()).padStart(2, '0'),
    dayPeriod,
  };
}

export function buildTimestampMetadata(capturedAtMs: number): TimestampMetadata {
  const date = new Date(capturedAtMs);
  const timeZone = resolveTimeZone();
  const timeZoneOffsetMinutes = -date.getTimezoneOffset();
  const dateParts = localDateParts(date, timeZone);
  const timeParts = localTimeParts(date, timeZone);
  const abbreviation = timeZoneAbbreviation(date, timeZone, timeZoneOffsetMinutes);
  return {
    timeZone,
    timeZoneOffsetMinutes,
    utcOffset: formatUtcOffset(timeZoneOffsetMinutes),
    localDate: `${dateParts.day} ${dateParts.month} ${dateParts.year}`,
    localTime: `${timeParts.hour}:${timeParts.minute} ${timeParts.dayPeriod} ${abbreviation}`,
  };
}

export async function prepareCaptureMetadata(
  pending: PendingPhotoCapture,
  onStage?: (stage: PhotoCaptureStage) => void,
): Promise<PhotoCaptureMetadata> {
  if (Date.now() - pending.capturedAtMs > MAX_CAPTURE_GPS_GAP_MS) {
    throw new PhotoCaptureError(
      'CAPTURE_EXPIRED',
      'This photo is too old to pair with a fresh GPS fix. Remove it and retake the photo.',
    );
  }
  onStage?.('processing-location');
  const gps = await acquireFreshGps(pending.capturedAtMs);
  onStage?.('processing-timestamp');
  const timestamp = buildTimestampMetadata(pending.capturedAtMs);
  const resolvedAddress = await resolveAddress(gps.latitude, gps.longitude);
  return {
    capturedAt: new Date(pending.capturedAtMs).toISOString(),
    gpsAcquiredAt: new Date(gps.gpsAcquiredAtMs).toISOString(),
    latitude: gps.latitude,
    longitude: gps.longitude,
    accuracyMeters: gps.accuracyMeters,
    timeZone: timestamp.timeZone,
    timeZoneOffsetMinutes: timestamp.timeZoneOffsetMinutes,
    utcOffset: timestamp.utcOffset,
    localDate: timestamp.localDate,
    localTime: timestamp.localTime,
    address: resolvedAddress.address,
    addressStatus: resolvedAddress.addressStatus,
    geocodedAt: resolvedAddress.geocodedAt,
    locationMocked: false,
    watermarkVersion: WATERMARK_VERSION,
  };
}

export function stampOutputDimensions(
  width: number | undefined,
  height: number | undefined,
): { width: number; height: number } {
  const safeWidth = Number.isFinite(width) && (width ?? 0) > 0 ? Number(width) : 1080;
  const safeHeight = Number.isFinite(height) && (height ?? 0) > 0 ? Number(height) : 1080;
  const longEdge = Math.max(safeWidth, safeHeight);
  const scale = Math.min(1, MAX_STAMP_DIMENSION / longEdge);
  return {
    width: Math.max(1, Math.round(safeWidth * scale)),
    height: Math.max(1, Math.round(safeHeight * scale)),
  };
}

export function watermarkLines(metadata: PhotoCaptureMetadata): string[] {
  const address = metadata.address?.trim();
  return [
    `Date: ${metadata.localDate}   Time: ${metadata.localTime}`,
    `Location: ${address || 'Address unavailable'}`,
    `Latitude: ${metadata.latitude.toFixed(6)}   Longitude: ${metadata.longitude.toFixed(6)}`,
    `Accuracy: ${Math.round(metadata.accuracyMeters)} m`,
  ];
}
