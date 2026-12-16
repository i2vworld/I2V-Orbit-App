import { useCallback, useEffect, useState } from 'react';
import { ApiError } from '../services/api/apiClient';
import {
  checkIn as checkInRequest,
  checkOut as checkOutRequest,
  getTodayAttendance,
} from '../services/api/attendanceService';
import {
  ATTENDANCE_FEATURE_ID,
  type MobileAttendance,
} from '../types/attendance.types';
import { useAuth } from './useAuth';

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
    getTodayAttendance()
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
        setAttendance(await getTodayAttendance());
      }
    } catch (loadError) {
      setError(errorMessage(loadError));
    } finally {
      setRefreshing(false);
    }
  }, [allowed, refreshPermissions]);

  const performCheckIn = useCallback(async () => {
    const next = await checkInRequest();
    setAttendance(next);
    return next;
  }, []);

  const performCheckOut = useCallback(async () => {
    const next = await checkOutRequest();
    setAttendance(next);
    return next;
  }, []);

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
