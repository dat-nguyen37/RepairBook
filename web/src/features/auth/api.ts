import { apiClient } from '../../api/client';

export type Role = 'OWNER' | 'MANAGER' | 'EMPLOYEE';
export type UserStatus = 'ACTIVE' | 'LOCKED';

export interface UserAccount {
  id: number;
  username: string;
  role: Role;
  status: UserStatus;
  employeeId: number | null;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: UserAccount;
}

export interface LoginPayload {
  username: string;
  password: string;
}

export interface ChangePasswordPayload {
  currentPassword: string;
  newPassword: string;
}

export interface CreateUserPayload {
  username: string;
  password: string;
  role: Role;
  employeeId?: number | null;
}

export interface UpdateUserPayload {
  status?: UserStatus;
  role?: Role;
}

export async function loginApi(payload: LoginPayload): Promise<TokenResponse> {
  const { data } = await apiClient.post<TokenResponse>('/auth/login', payload);
  return data;
}

export async function refreshApi(refreshToken: string): Promise<TokenResponse> {
  const { data } = await apiClient.post<TokenResponse>('/auth/refresh', { refreshToken });
  return data;
}

export async function logoutApi(refreshToken: string | null): Promise<void> {
  await apiClient.post('/auth/logout', { refreshToken });
}

export async function getMeApi(): Promise<UserAccount> {
  const { data } = await apiClient.get<UserAccount>('/auth/me');
  return data;
}

export async function changePasswordApi(payload: ChangePasswordPayload): Promise<void> {
  await apiClient.post('/auth/change-password', payload);
}

export async function getUserByEmployeeApi(employeeId: number): Promise<UserAccount | null> {
  const res = await apiClient.get<UserAccount>(`/users/by-employee/${employeeId}`);
  if (res.status === 204 || !res.data) {
    return null;
  }
  return res.data;
}

export async function createUserApi(payload: CreateUserPayload): Promise<UserAccount> {
  const { data } = await apiClient.post<UserAccount>('/users', payload);
  return data;
}

export async function updateUserApi(
  userId: number,
  payload: UpdateUserPayload,
): Promise<UserAccount> {
  const { data } = await apiClient.patch<UserAccount>(`/users/${userId}`, payload);
  return data;
}

export async function resetPasswordApi(userId: number, newPassword: string): Promise<void> {
  await apiClient.post(`/users/${userId}/reset-password`, { newPassword });
}

