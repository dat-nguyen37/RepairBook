import axios, { type InternalAxiosRequestConfig } from 'axios';
import { normalizeApiError } from './errors';

export interface AuthTokenHooks {
  getAccessToken: () => string | null;
  onUnauthorized?: () => Promise<string | null> | void;
}

let authHooks: AuthTokenHooks = {
  getAccessToken: () => null,
};

export function configureAuthHooks(hooks: AuthTokenHooks): void {
  authHooks = hooks;
}

export const apiClient = axios.create({
  baseURL: '/api/v1',
  timeout: 15_000,
  headers: {
    'Content-Type': 'application/json',
    Accept: 'application/json, application/problem+json',
  },
});

apiClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = authHooks.getAccessToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    // Chỗ gắn xử lý refresh token xoay vòng ở Lát cắt 1 (Auth)
    if (error?.response?.status === 401 && authHooks.onUnauthorized) {
      await authHooks.onUnauthorized();
    }
    return Promise.reject(normalizeApiError(error));
  },
);
