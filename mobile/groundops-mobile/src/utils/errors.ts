import { ApiError } from '../services/api/apiClient';

export function getLoginErrorMessage(error: unknown): string {
  if (!(error instanceof ApiError)) {
    return 'Sign-in failed. Try again.';
  }

  if (error.kind === 'network') {
    return 'The GroundOps server could not be reached. Check your connection and API URL.';
  }
  if (error.kind === 'timeout') {
    return 'The GroundOps server took too long to respond. Try again.';
  }

  switch (error.status) {
    case 400:
      return error.serverMessage || 'The sign-in request is invalid.';
    case 401:
      return 'Invalid username or password.';
    case 403:
      return 'This account is not permitted to sign in.';
    case 404:
    case 405:
      return 'The sign-in service is not available on this server.';
    case 503:
      return 'Authentication is not configured on the server.';
    default:
      if (error.status >= 500) {
        return 'The GroundOps server is temporarily unavailable. Try again later.';
      }
      return error.serverMessage || 'Sign-in failed. Try again.';
  }
}
