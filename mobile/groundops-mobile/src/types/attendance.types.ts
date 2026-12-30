export type AttendanceState = 'not_started' | 'on_duty' | 'completed';

export const ATTENDANCE_FEATURE_ID = 'FT0027';

export interface MobileAttendance {
  username: string;
  employeeName: string;
  date: string;
  today: boolean;
  state: AttendanceState;
  rawStatus: string | null;
  statusLabel: string;
  startedAt: string | null;
  endedAt: string | null;
  startedAtLabel: string | null;
  endedAtLabel: string | null;
  duration: string;
  attendanceId: string | null;
  timeZone: string;
  unitName: string | null;
  squadName: string | null;
  territoryName: string | null;
  fotName: string | null;
}

export interface AttendanceHistory {
  username: string;
  timeZone: string;
  count: number;
  records: MobileAttendance[];
}

export interface AttendanceCalendar {
  username: string;
  month: string;
  timeZone: string;
  count: number;
  records: MobileAttendance[];
}

export interface PermissionFeature {
  id: string;
  featureId: string;
  aliasFeatureId: string | null;
  featureName: string | null;
  moduleId: string | null;
  moduleName: string | null;
  active: boolean;
  granted: boolean;
  readOnly: boolean;
  source: string | null;
}

export interface MobilePermissions {
  id: string;
  username: string;
  displayName: string;
  roleId: string | null;
  roleName: string | null;
  tenantId: string | null;
  tenantName: string | null;
  active: boolean;
  superUser: boolean;
  grantedCount: number;
  activeFeatures: number;
  permissions: PermissionFeature[];
}

export interface LeaveRecord {
  id: string;
  userId: string;
  employeeName: string;
  roleName: string | null;
  unitName: string | null;
  squadName: string | null;
  territoryName: string | null;
  fotName: string | null;
  fromDate: string | null;
  toDate: string | null;
  leaveDays: number;
  purpose: string | null;
  approvedById: string | null;
  approvedByName: string | null;
  approvedDate: string | null;
  statusCode: number;
  statusLabel: string;
  remarks: string | null;
  approvalRemarks: string | null;
}

export interface LeavePage {
  content: LeaveRecord[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface MobileDirectoryItem {
  id: string;
  code: string;
  name: string;
  type: string | null;
  mobile: string | null;
  unitName: string | null;
  squadName: string | null;
  territoryName: string | null;
  fotName: string | null;
  active: boolean;
  createdBy: string | null;
}

export interface CorrectionRecord {
  id: string;
  squadName: string | null;
  territoryName: string | null;
  fotName: string | null;
  requesterName: string | null;
  requesterId: string | null;
  reason: string | null;
  correctionDate: string | null;
  approvedByName: string | null;
  approvedById: string | null;
  status: string | null;
}

export interface CorrectionPage {
  content: CorrectionRecord[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
  stats: {
    total: number;
    newCount: number;
    completedCount: number;
  };
}

export interface SubmitCorrectionInput {
  date: string;
  problem: string;
}

export interface CorrectionSubmissionResult {
  id: string | number | null;
  message: string;
}