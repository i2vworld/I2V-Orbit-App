export interface DemoMetrics {
  demos: number;
  observations: number;
  fieldDays: number;
  expense: number;
}

export interface DemoRow {
  id: string;
  farmerName: string | null;
  farmerMobile: string | null;
  crop: string | null;
  brand: string | null;
  demoDate: string | null;
  status: string | null;
  village: string | null;
  acres: string | null;
  expense: string | null;
  createdBy: string | null;
}

export interface DemoPage {
  source: 'CP' | 'SEED';
  metrics: DemoMetrics;
  content: DemoRow[];
}

export interface ExpenseRow {
  id: string;
  userName: string | null;
  employeeName: string | null;
  expenseType: string | null;
  amount: string | null;
  claimedOn: string | null;
  status: string | null;
  statusLabel: string | null;
  remarks: string | null;
}

export interface ExpensePage {
  tab: 'pending' | 'submitted';
  content: ExpenseRow[];
}

export interface MutationResult {
  id: string;
  message: string;
}

export interface DemoCreateInput {
  source: 'CP' | 'SEED';
  farmerName: string;
  farmerMobile: string;
  crop: string;
  brand: string;
  acres: string;
  demoDate: string;
  remarks: string;
}

export interface ExpenseSubTypeOption {
  id: string;
  name: string;
}

export interface ExpenseTypeOption {
  id: string;
  name: string;
  subTypes: ExpenseSubTypeOption[];
}

export interface ExpenseCreateInput {
  expenseType: string;
  expenseTypeId?: string;
  expenseSubTypeId?: string;
  activityId?: string;
  amount: string;
  expenseDate: string;
  remarks: string;
}

export interface ActivityCreateInput {
  activityType?: string;
  categoryId?: string;
  categoryCode?: string;
  categoryName?: string;
  itemId?: string;
  itemCode?: string;
  itemName?: string;
  farmerName: string;
  farmerMobile: string;
  crop: string;
  brand: string;
  remarks: string;
}

export interface LeaveCreateInput {
  fromDate: string;
  toDate: string;
  purpose: string;
  remarks: string;
}

export interface ActivityCategory {
  id: string;
  code: string;
  name: string;
  active: boolean;
  displayOrder: number;
}

export interface ActivityItem {
  categoryId: string;
  categoryCode: string;
  id: string;
  code: string;
  name: string;
  active: boolean;
  displayOrder: number;
}
export interface FarmerMeetingFotOption {
  id: string;
  name: string;
  l1Id: string | null;
  l1Name: string | null;
  l2Id: string | null;
  l2Name: string | null;
  l3Id: string | null;
  l3Name: string | null;
  l4Id: string | null;
  l4Name: string | null;
}

export interface FarmerMeetingOption {
  id: string;
  name: string;
}

export interface FarmerMeetingOptions {
  fots: FarmerMeetingFotOption[];
  brands: FarmerMeetingOption[];
  crops: FarmerMeetingOption[];
  fotAssignmentMessage?: string | null;
}

export interface FarmerMeetingVillageOption {
  id: string;
  name: string;
  fotId: string;
}

export type CaptureAddressStatus = 'RESOLVED' | 'UNAVAILABLE' | 'FAILED';

export interface PhotoCaptureMetadata {
  capturedAt: string;
  gpsAcquiredAt: string;
  latitude: number;
  longitude: number;
  accuracyMeters: number;
  timeZone: string;
  timeZoneOffsetMinutes: number;
  utcOffset: string;
  localDate: string;
  localTime: string;
  address: string | null;
  addressStatus: CaptureAddressStatus;
  geocodedAt: string | null;
  locationMocked: boolean;
  watermarkVersion: number;
}

export interface FarmerMeetingPhotoInfo {
  photoId: string | null;
  sequence: number;
  originalFileName: string | null;
  storedName: string | null;
  contentType: string | null;
  size: number;
  url: string | null;
  uploadedAt: string | null;
  capture?: PhotoCaptureMetadata | null;
}

export interface FarmerMeetingDetail {
  id: string;
  fotId: string | null;
  fotName: string | null;
  activityDate: string | null;
  brandId: string | null;
  brandName: string | null;
  cropId: string | null;
  cropName: string | null;
  villageId: string | null;
  villageName: string | null;
  farmersCount: number;
  remarks: string | null;
  photos: FarmerMeetingPhotoInfo[];
  createdBy: string | null;
  tenantId: string | null;
  activityId: string | null;
  activityName: string | null;
  activityCategory: string | null;
}

export interface FarmerMeetingSubmitResult {
  id: string;
  message: string;
  photoCount: number;
}

export interface LocalFarmerMeetingPhoto {
  uri: string;
  fileName: string;
  mimeType: string;
  size?: number;
  width?: number;
  height?: number;
  file?: Blob;
  captureMetadata?: PhotoCaptureMetadata;
}