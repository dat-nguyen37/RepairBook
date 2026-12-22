import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  addPayRateApi,
  createEmployeeApi,
  getEmployeeApi,
  listEmployeesApi,
  listPayRatesApi,
  updateEmployeeApi,
  type CreateEmployeePayload,
  type CreatePayRatePayload,
  type EmployeeListParams,
  type UpdateEmployeePayload,
} from './api';
import {
  createUserApi,
  getUserByEmployeeApi,
  resetPasswordApi,
  updateUserApi,
  type CreateUserPayload,
  type UpdateUserPayload,
} from '../auth/api';

export const employeeKeys = {
  all: ['employees'] as const,
  list: (params: EmployeeListParams) => ['employees', 'list', params] as const,
  detail: (id: number) => ['employees', 'detail', id] as const,
  payRates: (id: number) => ['employees', 'payRates', id] as const,
  account: (id: number) => ['employees', 'account', id] as const,
};

export function useEmployees(params: EmployeeListParams, enabled = true) {
  return useQuery({
    queryKey: employeeKeys.list(params),
    queryFn: () => listEmployeesApi(params),
    enabled,
  });
}

export function useEmployee(id: number) {
  return useQuery({
    queryKey: employeeKeys.detail(id),
    queryFn: () => getEmployeeApi(id),
    enabled: Number.isFinite(id) && id > 0,
  });
}

export function useCreateEmployee() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateEmployeePayload) => createEmployeeApi(payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: employeeKeys.all });
    },
  });
}

export function useUpdateEmployee(id: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: UpdateEmployeePayload) => updateEmployeeApi(id, payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: employeeKeys.all });
      void queryClient.invalidateQueries({ queryKey: employeeKeys.detail(id) });
    },
  });
}

export function usePayRates(employeeId: number, enabled = true) {
  return useQuery({
    queryKey: employeeKeys.payRates(employeeId),
    queryFn: () => listPayRatesApi(employeeId),
    enabled: enabled && Number.isFinite(employeeId) && employeeId > 0,
  });
}

export function useAddPayRate(employeeId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreatePayRatePayload) => addPayRateApi(employeeId, payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: employeeKeys.payRates(employeeId) });
    },
  });
}

export function useEmployeeAccount(employeeId: number, enabled = true) {
  return useQuery({
    queryKey: employeeKeys.account(employeeId),
    queryFn: () => getUserByEmployeeApi(employeeId),
    enabled: enabled && Number.isFinite(employeeId) && employeeId > 0,
  });
}

export function useCreateEmployeeAccount(employeeId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateUserPayload) => createUserApi({ ...payload, employeeId }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: employeeKeys.account(employeeId) });
    },
  });
}

export function useUpdateEmployeeAccount(employeeId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ userId, payload }: { userId: number; payload: UpdateUserPayload }) =>
      updateUserApi(userId, payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: employeeKeys.account(employeeId) });
    },
  });
}

export function useResetEmployeePassword() {
  return useMutation({
    mutationFn: ({ userId, newPassword }: { userId: number; newPassword: string }) =>
      resetPasswordApi(userId, newPassword),
  });
}

