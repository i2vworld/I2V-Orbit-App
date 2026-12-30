export interface GrowerRecord {
  id: string;
  name: string;
  mobile: string | null;
  village: string | null;
  crop: string | null;
  brand: string | null;
  demoCount: number;
  lastDemoDate: string | null;
}

export interface GrowerListResponse {
  content: GrowerRecord[];
}
