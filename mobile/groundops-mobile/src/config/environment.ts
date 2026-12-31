const DEFAULT_API_BASE_URL = 'http://10.0.2.2:8080/api';
const DEFAULT_TIMEOUT_MS = 60_000;

function normalizeBaseUrl(value: string): string {
  return value.replace(/\/+$/, '');
}

function parseTimeout(value: string | undefined): number {
  const parsed = Number(value);
  if (!Number.isFinite(parsed)) {
    return DEFAULT_TIMEOUT_MS;
  }
  return Math.min(Math.max(parsed, 5_000), 60_000);
}

export const API_BASE_URL = normalizeBaseUrl(
  process.env.EXPO_PUBLIC_API_BASE_URL?.trim() || DEFAULT_API_BASE_URL,
);

export const API_TIMEOUT_MS = parseTimeout(process.env.EXPO_PUBLIC_API_TIMEOUT_MS);

const DEFAULT_KYC_URL =
  'https://i2v-adhyhgbnargpfegb.southindia-01.azurewebsites.net/careers/kyc';

/** Public KYC page. Override with EXPO_PUBLIC_KYC_URL if the deployment changes. */
export const KYC_URL = process.env.EXPO_PUBLIC_KYC_URL?.trim() || DEFAULT_KYC_URL;

const DEFAULT_TAMBOLA_URL =
  'https://tambolav3-bgcvc0gphkf4bygy.southindia-01.azurewebsites.net';

/** Tambola web app. Override with EXPO_PUBLIC_TAMBOLA_URL if the deployment changes. */
export const TAMBOLA_URL =
  process.env.EXPO_PUBLIC_TAMBOLA_URL?.trim() || DEFAULT_TAMBOLA_URL;

export const AUTH_ENDPOINTS = {
  mobileLogin: '/auth/mobile/login',
  legacyLogin: '/auth/login',
  profile: '/auth/me',
} as const;

const DEFAULT_WEATHER_TEMPERATURE_C = 31;

function parseWeatherTemperature(value: string | undefined): number {
  const parsed = Number(value);
  if (!Number.isFinite(parsed) || Math.abs(parsed) > 60) {
    return DEFAULT_WEATHER_TEMPERATURE_C;
  }
  return Math.round(parsed);
}

/**
 * The reference screen shows a configured weather pill. No weather provider is
 * present in the restored backend, so this is an explicit display
 * configuration rather than a fabricated live reading. Override it with
 * EXPO_PUBLIC_WEATHER_TEMPERATURE_C when a provider is added.
 */
export const WEATHER = {
  temperatureC: parseWeatherTemperature(process.env.EXPO_PUBLIC_WEATHER_TEMPERATURE_C),
  condition: 'sunny' as const,
  isLive: false,
};
