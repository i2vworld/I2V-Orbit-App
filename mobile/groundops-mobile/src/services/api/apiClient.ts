import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios';
import { API_BASE_URL, API_TIMEOUT_MS } from '../../config/environment';

export type ApiErrorKind =
  | 'network'
  | 'timeout'
  | 'unauthorized'
  | 'forbidden'
  | 'not_found'
  | 'server'
  | 'client'
  | 'unknown';

export class ApiError extends Error {
  readonly status: number;
  readonly kind: ApiErrorKind;
  readonly serverMessage?: string;
  readonly path?: string;

  constructor(
    message: string,
    status: number,
    kind: ApiErrorKind,
    options?: { serverMessage?: string; path?: string },
  ) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.kind = kind;
    this.serverMessage = options?.serverMessage;
    this.path = options?.path;
  }
}

interface ProblemPayload {
  title?: unknown;
  detail?: unknown;
  message?: unknown;
}

let accessToken: string | null = null;

export function setApiAccessToken(token: string | null): void {
  accessToken = token;
}

function readServerMessage(data: unknown): string | undefined {
  if (!data || typeof data !== 'object') {
    return undefined;
  }
  const payload = data as ProblemPayload;
  if (typeof payload.detail === 'string' && payload.detail.trim()) {
    return payload.detail.trim();
  }
  if (typeof payload.message === 'string' && payload.message.trim()) {
    return payload.message.trim();
  }
  if (typeof payload.title === 'string' && payload.title.trim()) {
    return payload.title.trim();
  }
  return undefined;
}

function statusKind(status: number): ApiErrorKind {
  if (status === 401) return 'unauthorized';
  if (status === 403) return 'forbidden';
  if (status === 404) return 'not_found';
  if (status >= 500) return 'server';
  if (status >= 400) return 'client';
  return 'unknown';
}

function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) {
    return error;
  }

  if (!axios.isAxiosError(error)) {
    return new ApiError('Sign-in failed. Try again.', 0, 'unknown');
  }

  const axiosError = error as AxiosError<unknown>;
  const path = axiosError.config?.url;

  if (axiosError.code === 'ECONNABORTED' || axiosError.code === 'ETIMEDOUT') {
    return new ApiError(
      'The GroundOps server took too long to respond. Try again.',
      0,
      'timeout',
      { path },
    );
  }

  if (!axiosError.response) {
    return new ApiError(
      'The GroundOps server could not be reached. Check your connection and API URL.',
      0,
      'network',
      { path },
    );
  }

  const status = axiosError.response.status;
  const serverMessage = readServerMessage(axiosError.response.data);
  return new ApiError(
    serverMessage ?? 'The GroundOps server returned an error.',
    status,
    statusKind(status),
    { serverMessage, path },
  );
}

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: API_TIMEOUT_MS,
  headers: {
    Accept: 'application/json',
    'Content-Type': 'application/json',
  },
});

apiClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  (error: unknown) => Promise.reject(toApiError(error)),
);
