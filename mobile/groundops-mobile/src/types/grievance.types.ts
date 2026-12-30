export type GrievancePriority = 'LOW' | 'MEDIUM' | 'HIGH';

/** Status codes returned by the backend: 0 Open, 1 In Review, 2 Resolved, 3 Closed. */
export type GrievanceStatusCode = '0' | '1' | '2' | '3';

export interface GrievanceRow {
  id: string;
  category: string;
  subject: string;
  description: string;
  priority: string;
  status: string;
  statusLabel: string;
  resolutionRemarks: string | null;
  createdAt: string;
  updatedAt: string | null;
}

export interface GrievancePage {
  content: GrievanceRow[];
}

export interface GrievanceCreateInput {
  category: string;
  subject: string;
  description: string;
  priority: GrievancePriority;
}

export interface GrievanceMutationResult {
  id: string;
  message: string;
}
