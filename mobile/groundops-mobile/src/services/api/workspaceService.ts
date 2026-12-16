import type {
  ActivityCategory,
  ActivityCreateInput,
  ActivityItem,
  DemoCreateInput,
  FarmerMeetingOptions,
  FarmerMeetingSubmitResult,
  LocalFarmerMeetingPhoto,
  DemoPage,
  ExpenseCreateInput,
  ExpensePage,
  ExpenseTypeOption,
  LeaveCreateInput,
  MutationResult,
} from '../../types/workspace.types';
import { apiClient } from './apiClient';

const BASE = '/mobile/workspace';

export async function getDemos(
  source: 'CP' | 'SEED',
  search = '',
): Promise<DemoPage> {
  const response = await apiClient.get<DemoPage>(`${BASE}/demos`, {
    params: { source, search: search.trim() || undefined },
  });
  return response.data;
}

export async function createDemo(input: DemoCreateInput): Promise<MutationResult> {
  const response = await apiClient.post<MutationResult>(`${BASE}/demos`, input);
  return response.data;
}

export async function getExpenses(
  tab: 'pending' | 'submitted',
): Promise<ExpensePage> {
  const response = await apiClient.get<ExpensePage>(`${BASE}/expenses`, {
    params: { tab },
  });
  return response.data;
}

export async function getExpenseOptions(): Promise<ExpenseTypeOption[]> {
  const response = await apiClient.get<ExpenseTypeOption[]>(`${BASE}/expenses/options`);
  return response.data;
}

export async function createExpense(
  input: ExpenseCreateInput,
): Promise<MutationResult> {
  const response = await apiClient.post<MutationResult>(`${BASE}/expenses`, input);
  return response.data;
}

export async function createActivity(
  input: ActivityCreateInput,
): Promise<MutationResult> {
  const response = await apiClient.post<MutationResult>(`${BASE}/activities`, input);
  return response.data;
}

export async function createLeave(input: LeaveCreateInput): Promise<MutationResult> {
  const response = await apiClient.post<MutationResult>(`${BASE}/leaves`, input);
  return response.data;
}

export async function getActivityCategories(search = ''): Promise<ActivityCategory[]> {
  const response = await apiClient.get<ActivityCategory[]>('/mobile/activities/categories', {
    params: { search: search.trim() || undefined },
  });
  return response.data;
}

export async function getActivityItems(
  categoryId: string,
  search = '',
): Promise<ActivityItem[]> {
  const response = await apiClient.get<ActivityItem[]>(
    `/mobile/activities/categories/${encodeURIComponent(categoryId)}/items`,
    {
      params: { search: search.trim() || undefined },
    },
  );
  return response.data;
}
export async function getFarmerEngagementOptions(): Promise<FarmerMeetingOptions> {
  const response = await apiClient.get<FarmerMeetingOptions>('/mobile/farmer-meetings/options');
  return response.data;
}

export async function submitFarmerEngagementActivity(
  fields: {
    activityId: string;
    fotId: string;
    activityDate: string;
    brandId: string;
    cropId: string;
    locationVillage: string;
    farmersCount: string;
    remarks: string;
    clientRequestId: string;
  },
  photos: LocalFarmerMeetingPhoto[],
  onProgress?: (percent: number) => void,
): Promise<FarmerMeetingSubmitResult> {
  const form = new FormData();
  form.append('activityId', fields.activityId);
  form.append('fotId', fields.fotId);
  form.append('activityDate', fields.activityDate);
  form.append('brandId', fields.brandId);
  form.append('cropId', fields.cropId);
  form.append('locationVillage', fields.locationVillage);
  form.append('farmersCount', fields.farmersCount);
  form.append('remarks', fields.remarks);
  form.append('clientRequestId', fields.clientRequestId);
  form.append(
    'photoMetadata',
    JSON.stringify(photos.map((photo) => photo.captureMetadata ?? null)),
  );
  photos.forEach((photo, index) => {
    if (photo.file) {
      form.append('photos', photo.file, photo.fileName);
    } else {
      form.append('photos', {
        uri: photo.uri,
        name: photo.fileName || `activity-${index + 1}.jpg`,
        type: photo.mimeType || 'image/jpeg',
      } as never);
    }
  });
  const response = await apiClient.post<FarmerMeetingSubmitResult>(
    '/mobile/farmer-meetings',
    form,
    {
      timeout: 90000,
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress: (event) => {
        if (!onProgress) {
          return;
        }
        const total = event.total || 0;
        const percent = total > 0 ? Math.round((event.loaded / total) * 100) : 0;
        onProgress(Math.max(0, Math.min(100, percent)));
      },
    },
  );
  return response.data;
}