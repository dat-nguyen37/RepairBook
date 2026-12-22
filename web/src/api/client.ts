import axios, { type AxiosRequestConfig, type InternalAxiosRequestConfig } from 'axios';
import { normalizeApiError } from './errors';

export interface AuthTokenHooks {
  getAccessToken: () => string | null;
  refreshAccessToken?: () => Promise<string | null>;
  onAuthFailure?: () => void;
}

let authHooks: AuthTokenHooks = {
  getAccessToken: () => null,
};

let refreshPromise: Promise<string | null> | null = null;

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

interface RetryableRequestConfig extends AxiosRequestConfig {
  _retry?: boolean;
}

apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error?.config as RetryableRequestConfig | undefined;
    const status = error?.response?.status;
    const requestUrl = originalRequest?.url ?? '';
    const isAuthEndpoint =
      requestUrl.includes('/auth/login') || requestUrl.includes('/auth/refresh');

    if (
      status === 401 &&
      originalRequest &&
      !originalRequest._retry &&
      !isAuthEndpoint &&
      authHooks.refreshAccessToken
    ) {
      originalRequest._retry = true;
      try {
        if (!refreshPromise) {
          refreshPromise = authHooks.refreshAccessToken().finally(() => {
            refreshPromise = null;
          });
        }
        const newAccessToken = await refreshPromise;
        if (newAccessToken) {
          originalRequest.headers = {
            ...originalRequest.headers,
            Authorization: `Bearer ${newAccessToken}`,
          };
          return apiClient(originalRequest);
        }
      } catch {
        // Refresh thất bại -> chuyển về luồng đăng xuất
      }
      authHooks.onAuthFailure?.();
    }

    return Promise.reject(normalizeApiError(error));
  },
);
