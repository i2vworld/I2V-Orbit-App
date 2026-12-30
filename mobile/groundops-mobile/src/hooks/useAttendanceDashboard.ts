import { useCallback, useEffect, useState } from 'react';
import { ApiError } from '../services/api/apiClient';
import { getTodayAttendance } from '../services/api/attendanceService';
import { attendanceActionResilient } from '../services/offline/offlineMutations';
import {
  attendanceTodayCacheKey,
  cachedOrFetch,
  writeCache,
} from '../services/offline/readCache';
import {
  ATTENDANCE_FEATURE_ID,
  type MobileAttendance,
} from '../types/attendance.types';
import { useAuth } from './useAuth';

export type AttendanceActionResult = 'synced' | 'queued';

const ON_DUTY_LABEL = 'On duty';
const COMPLETED_LABEL = 'Completed';

function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.kind === 'network') {
      return 'The local GroundOps server could not be reached. Check Wi-Fi and the API URL.';
    }
    if (error.kind === 'timeout') {
      return 'The GroundOps server took too long to respond. Try again.';
    }
    return error.serverMessage || error.message;
  }
  return 'Attendance could not be loaded. Try again.';
}

function pad2(value: number): string {
  return value < 10 ? `0${value}` : String(value);
}

/** Local calendar date as YYYY-MM-DD (matches the server's date field). */
function localDateString(date: Date): string {
  return `${date.getFullYear()}-${pad2(date.getMonth() + 1)}-${pad2(date.getDate())}`;
}

/** Matches the server's `hh:mm a` display format (e.g. `09:05 AM`). */
function localTimeLabel(date: Date): string {
  const hours24 = date.getHours();
  const period = hours24 >= 12 ? 'PM' : 'AM';
  const hours12 = hours24 % 12 === 0 ? 12 : hours24 % 12;
  return `${pad2(hours12)}:${pad2(date.getMinutes())} ${period}`;
}

/**
 * Builds the local attendance snapshot shown right after an offline check-in
 * or check-out. It is replaced by the server payload once the action syncs.
 */
function buildOptimisticAttendance(
  previous: MobileAttendance | null,
  action: 'check_in' | 'check_out',
  username: string,
): MobileAttendance {
  const now = new Date();
  const iso = now.toISOString();
  const timeLabel = localTimeLabel(now);
  const base: MobileAttendance = previous ?? {
    username,
    employeeName: '',
    date: localDateString(now),
    today: true,
    state: 'not_started',
    rawStatus: null,
    statusLabel: 'Not started',
    startedAt: null,
    endedAt: null,
    startedAtLabel: null,
    endedAtLabel: null,
    duration: '00:00',
    attendanceId: null,
    timeZone: '',
    unitName: null,
    squadName: null,
    territoryName: null,
    fotName: null,
  };

  if (action === 'check_in') {
    return {
      ...base,
      today: true,
      state: 'on_duty',
      statusLabel: ON_DUTY_LABEL,
      startedAt: base.startedAt ?? iso,
      startedAtLabel: base.startedAtLabel ?? timeLabel,
      endedAt: null,
      endedAtLabel: null,
    };
  }

  return {
    ...base,
    today: true,
    state: 'completed',
    statusLabel: base.rawStatus || COMPLETED_LABEL,
    startedAt: base.startedAt ?? iso,
    startedAtLabel: base.startedAtLabel ?? timeLabel,
    endedAt: iso,
    endedAtLabel: timeLabel,
  };
}

function cacheAttendance(
  username: string | null,
  attendance: MobileAttendance,
): void {
  if (!username) {
    return;
  }
  void writeCache(attendanceTodayCacheKey(username), attendance);
}

export function useAttendanceDashboard() {
  const {
    session,
    permissions,
    permissionLoading,
    permissionError,
    refreshPermissions,
  } = useAuth();
  const username = session?.username ?? null;
  const [attendance, setAttendance] = useState<MobileAttendance | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const allowed =
    permissions?.permissions?.some(
      (feature) =>
        feature.featureId === ATTENDANCE_FEATURE_ID && feature.granted,
    ) ?? false;

  useEffect(() => {
    let active = true;
    setAttendance(null);
    setError(null);

    if (!username) {
      setLoading(false);
      return () => {
        active = false;
      };
    }
    if (permissionLoading) {
      setLoading(true);
      return () => {
        active = false;
      };
    }
    if (!allowed) {
      setLoading(false);
      return () => {
        active = false;
      };
    }

    setLoading(true);
    cachedOrFetch(attendanceTodayCacheKey(username), () => getTodayAttendance())
      .then((next) => {
        if (active) {
          setAttendance(next);
        }
      })
      .catch((loadError) => {
        if (active) {
          setError(errorMessage(loadError));
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [allowed, permissionLoading, username]);

  const refresh = useCallback(async () => {
    setRefreshing(true);
    setError(null);
    try {
      await refreshPermissions();
      if (allowed) {
        const next = username
          ? await cachedOrFetch(attendanceTodayCacheKey(username), () =>
              getTodayAttendance(),
            )
          : await getTodayAttendance();
        setAttendance(next);
      }
    } catch (loadError) {
      setError(errorMessage(loadError));
    } finally {
      setRefreshing(false);
    }
  }, [allowed, refreshPermissions, username]);

  const performCheckIn = useCallback(async (): Promise<AttendanceActionResult> => {
    const result = await attendanceActionResilient(username ?? '', 'check_in');
    if (result.queued) {
      const next = buildOptimisticAttendance(
        attendance,
        'check_in',
        username ?? '',
      );
      setAttendance(next);
      cacheAttendance(username, next);
      return 'queued';
    }
    if (result.attendance) {
      setAttendance(result.attendance);
      cacheAttendance(username, result.attendance);
    }
    return 'synced';
  }, [attendance, username]);

  const performCheckOut = useCallback(async (): Promise<AttendanceActionResult> => {
    const result = await attendanceActionResilient(username ?? '', 'check_out');
    if (result.queued) {
      const next = buildOptimisticAttendance(
        attendance,
        'check_out',
        username ?? '',
      );
      setAttendance(next);
      cacheAttendance(username, next);
      return 'queued';
    }
    if (result.attendance) {
      setAttendance(result.attendance);
      cacheAttendance(username, result.attendance);
    }
    return 'synced';
  }, [attendance, username]);

  return {
    attendance,
    hasPermission: permissionLoading ? null : allowed,
    loading,
    refreshing,
    error: permissionError || error,
    refresh,
    checkIn: performCheckIn,
    checkOut: performCheckOut,
    errorMessage,
  };
}
