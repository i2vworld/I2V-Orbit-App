export interface LoginCredentials {
  username: string;
  password: string;
}

export interface LoginResponse {
  id: string;
  username: string;
  displayName: string;
  role: string;
  accessToken: string;
  tokenType: string;
  expiresAt: number;
}

export interface AuthSession {
  id: string;
  username: string;
  displayName: string;
  role: string;
  roleId?: string;
  tenantId?: string;
  tenantName?: string;
  accessToken: string;
  tokenType: string;
  expiresAt: number;
}

export interface UserProfile {
  id: string;
  username: string;
  displayName: string;
  role: string;
  roleId?: string;
  tenantId?: string;
  tenantName?: string;
}
