export interface ActivityHistoryRow {
  id: string;
  localId: string | null;
  categoryName: string | null;
  activityName: string | null;
  farmerName: string | null;
  farmerMobile: string | null;
  crop: string | null;
  brand: string | null;
  village: string | null;
  farmersCount: number | null;
  remarks: string | null;
  status: string | null;
  activityDate: string | null;
  createdAt: string | null;
  hasPhotos: boolean;
  expenseLinked: boolean;
}

export interface ActivityHistoryPage {
  content: ActivityHistoryRow[];
}
