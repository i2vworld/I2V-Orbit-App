import { useMemo } from 'react'
import { fetchAttendanceUserRoles } from '../api/attendanceUserRoles'
import { useApiQuery } from './useApiQuery'

/**
 * Role names for employee IDs, sourced from UserDetails.RoleName (the
 * authoritative profile role). Attendance has no role column and the leave
 * register is incomplete, so it must not be used as the role source.
 */
export default function useLeaveRoles(enabled = true) {
  const query = useApiQuery(
    (signal) => fetchAttendanceUserRoles(signal),
    [],
    { enabled },
  )

  const roles = useMemo(
    () =>
      new Map(
        (query.data || [])
          .filter((row) => row.userId && row.roleName)
          .map((row) => [String(row.userId).trim().toLowerCase(), row.roleName.trim()]),
      ),
    [query.data],
  )

  return { roles, loading: query.loading, error: query.error, reload: query.reload }
}
