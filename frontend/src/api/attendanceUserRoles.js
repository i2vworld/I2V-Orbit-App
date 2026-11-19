import { API_BASE, ApiError } from './client'

/** Minimal UserDetails role map for the Attendance employee table. */
export async function fetchAttendanceUserRoles(signal) {
  let response
  try {
    response = await fetch(`${API_BASE}/attendance/user-roles`, {
      method: 'GET',
      headers: { Accept: 'application/json' },
      signal,
    })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new ApiError(
      'The attendance API could not be reached. Make sure the Spring Boot backend is running on port 8080.',
      0,
      error,
    )
  }

  const payload = await response.json().catch(() => null)
  if (!response.ok) {
    const message =
      payload?.detail || payload?.message || `The attendance API returned HTTP ${response.status}.`
    throw new ApiError(message, response.status, payload)
  }
  return payload || []
}
