import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  addExpenseAttachmentsApi,
  approveExpenseClaimApi,
  cancelExpenseClaimApi,
  createExpenseClaimApi,
  getExpenseClaimApi,
  listExpenseClaimsApi,
  rejectExpenseClaimApi,
  type CreateExpensePayload,
  type ExpenseListParams,
} from './api';

export const expenseKeys = {
  all: ['expenses'] as const,
  list: (params: ExpenseListParams) => [...expenseKeys.all, 'list', params] as const,
  detail: (id: number) => [...expenseKeys.all, 'detail', id] as const,
};

export function useExpenseList(params: ExpenseListParams, enabled = true) {
  return useQuery({
    queryKey: expenseKeys.list(params),
    queryFn: () => listExpenseClaimsApi(params),
    enabled,
  });
}

export function useExpenseDetail(id: number | null) {
  return useQuery({
    queryKey: expenseKeys.detail(id ?? 0),
    queryFn: () => getExpenseClaimApi(id as number),
    enabled: id !== null && id > 0,
  });
}

export function useCreateExpense() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateExpensePayload) => createExpenseClaimApi(payload),
    onSuccess: () => qc.invalidateQueries({ queryKey: expenseKeys.all }),
  });
}

export function useAddExpenseAttachments() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, files }: { id: number; files: File[] }) =>
      addExpenseAttachmentsApi(id, files),
    onSuccess: (_, vars) => {
      qc.invalidateQueries({ queryKey: expenseKeys.all });
      qc.invalidateQueries({ queryKey: expenseKeys.detail(vars.id) });
    },
  });
}

export function useApproveExpense() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, version }: { id: number; version?: number }) =>
      approveExpenseClaimApi(id, version),
    onSuccess: (_, vars) => {
      qc.invalidateQueries({ queryKey: expenseKeys.all });
      qc.invalidateQueries({ queryKey: expenseKeys.detail(vars.id) });
    },
  });
}

export function useRejectExpense() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, reason, version }: { id: number; reason: string; version?: number }) =>
      rejectExpenseClaimApi(id, reason, version),
    onSuccess: (_, vars) => {
      qc.invalidateQueries({ queryKey: expenseKeys.all });
      qc.invalidateQueries({ queryKey: expenseKeys.detail(vars.id) });
    },
  });
}

export function useCancelExpense() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, version }: { id: number; version?: number }) =>
      cancelExpenseClaimApi(id, version),
    onSuccess: (_, vars) => {
      qc.invalidateQueries({ queryKey: expenseKeys.all });
      qc.invalidateQueries({ queryKey: expenseKeys.detail(vars.id) });
    },
  });
}
