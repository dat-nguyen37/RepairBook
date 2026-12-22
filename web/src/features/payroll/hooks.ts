import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  addAdjustmentApi,
  createPayrollPeriodApi,
  deleteAdjustmentApi,
  getMyPayslipsApi,
  getPayrollPreviewApi,
  listPayrollPeriodsApi,
  lockPayrollPeriodApi,
  overrideEmployeeWorkdaysApi,
  payPayrollPeriodApi,
  unlockPayrollPeriodApi,
  updateStandardWorkdaysApi,
  type AdjustmentType,
} from './api';

export const payrollKeys = {
  all: ['payroll'] as const,
  periods: (page: number, size: number) => [...payrollKeys.all, 'periods', page, size] as const,
  preview: (periodId: number) => [...payrollKeys.all, 'preview', periodId] as const,
  myPayslips: () => [...payrollKeys.all, 'me'] as const,
};

export function usePayrollPeriods(page = 0, size = 20) {
  return useQuery({
    queryKey: payrollKeys.periods(page, size),
    queryFn: () => listPayrollPeriodsApi(page, size),
  });
}

export function usePayrollPreview(periodId: number) {
  return useQuery({
    queryKey: payrollKeys.preview(periodId),
    queryFn: () => getPayrollPreviewApi(periodId),
    enabled: periodId > 0,
  });
}

export function useMyPayslips() {
  return useQuery({
    queryKey: payrollKeys.myPayslips(),
    queryFn: () => getMyPayslipsApi(),
  });
}

export function useCreatePayrollPeriod() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: { year: number; month: number; standardWorkdays: number }) =>
      createPayrollPeriodApi(payload),
    onSuccess: () => qc.invalidateQueries({ queryKey: payrollKeys.all }),
  });
}

export function useUpdateStandardWorkdays() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ periodId, standardWorkdays }: { periodId: number; standardWorkdays: number }) =>
      updateStandardWorkdaysApi(periodId, standardWorkdays),
    onSuccess: () => qc.invalidateQueries({ queryKey: payrollKeys.all }),
  });
}

export function useOverrideEmployeeWorkdays() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({
      periodId,
      employeeId,
      standardWorkdaysOverride,
    }: {
      periodId: number;
      employeeId: number;
      standardWorkdaysOverride: number | null;
    }) => overrideEmployeeWorkdaysApi(periodId, employeeId, standardWorkdaysOverride),
    onSuccess: () => qc.invalidateQueries({ queryKey: payrollKeys.all }),
  });
}

export function useAddAdjustment() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({
      periodId,
      payload,
    }: {
      periodId: number;
      payload: { employeeId: number; type: AdjustmentType; amount: number; reason: string };
    }) => addAdjustmentApi(periodId, payload),
    onSuccess: () => qc.invalidateQueries({ queryKey: payrollKeys.all }),
  });
}

export function useDeleteAdjustment() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (adjustmentId: number) => deleteAdjustmentApi(adjustmentId),
    onSuccess: () => qc.invalidateQueries({ queryKey: payrollKeys.all }),
  });
}

export function useLockPayrollPeriod() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (periodId: number) => lockPayrollPeriodApi(periodId),
    onSuccess: () => qc.invalidateQueries({ queryKey: payrollKeys.all }),
  });
}

export function useUnlockPayrollPeriod() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ periodId, reason }: { periodId: number; reason: string }) =>
      unlockPayrollPeriodApi(periodId, reason),
    onSuccess: () => qc.invalidateQueries({ queryKey: payrollKeys.all }),
  });
}

export function usePayPayrollPeriod() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (periodId: number) => payPayrollPeriodApi(periodId),
    onSuccess: () => qc.invalidateQueries({ queryKey: payrollKeys.all }),
  });
}
