import type {
  AttendanceCalendar,
  AttendanceHistory,
  CorrectionPage,
  MobileAttendance,
  MobilePermissions,
} from '../../types/attendance.types';
import { ApiError, apiClient } from './apiClient';

const BASE = '/mobile/attendance';

function validateAttendance(payload: MobileAttendance): MobileAttendance {
  if (
    !payload ||
    typeof payload.state !== 'string' ||
    typeof payload.date !== 'string' ||
    typeof payload.username !== 'string'
  ) {
    throw new ApiError('The server returned invalid attendance data.', 0, 'unknown');
  }
  return payload;
}

export async function getTodayAttendance(): Promise<MobileAttendance> {
  const response = await apiClient.get<MobileAttendance>(`${BASE}/today`);
  return validateAttendance(response.data);
}

export async function checkIn(
  latitude?: string | null,
  longitude?: string | null,
): Promise<MobileAttendance> {
  const response = await apiClient.post<MobileAttendance>(`${BASE}/check-in`, {
    latitude: latitude || null,
    longitude: longitude || null,
  });
  return validateAttendance(response.data);
}

export async function checkOut(
  latitude?: string | null,
  longitude?: string | null,
): Promise<MobileAttendance> {
  const response = await apiClient.post<MobileAttendance>(`${BASE}/check-out`, {
    latitude: latitude || null,
    longitude: longitude || null,
  });
  return validateAttendance(response.data);
}

export async function getAttendanceHistory(limit = 50): Promise<AttendanceHistory> {
  const response = await apiClient.get<AttendanceHistory>(`${BASE}/history`, {
    params: { limit },
  });
  return response.data;
}

export async function getAttendanceCalendar(month: string): Promise<AttendanceCalendar> {
  const response = await apiClient.get<AttendanceCalendar>(`${BASE}/calendar`, {
    params: { month },
  });
  return response.data;
}

export async function getMobilePermissions(): Promise<MobilePermissions> {
  const response = await apiClient.get<MobilePermissions>('/mobile/permissions');
  return response.data;
}

export async function getCorrections(): Promise<CorrectionPage> {
  const response = await apiClient.get<CorrectionPage>('/mobile/attendance/corrections', {
    params: { page: 0, size: 100 },
  });
  return response.data;
}