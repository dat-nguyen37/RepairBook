import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  approveAttendanceApi,
  bulkAttendanceApi,
  checkInApi,
  checkOutApi,
  decideOvertimeApi,
  getMyMonthlyAttendanceApi,
  listAllMonthAttendanceApi,
  listAttendanceApi,
  listOvertimeApi,
  rejectAttendanceApi,
  submitAttendanceRequestApi,
  upsertAttendanceApi,
  type AttendanceListParams,
  type AttendanceRequestCreatePayload,
  type BulkAttendancePayload,
  type OvertimeDecisionPayload,
  type OvertimeListParams,
  type UpsertAttendancePayload,
} from './api';

export const attendanceKeys = {
  all: ['attendance'] as const,
  myMonth: (month: string) => [...attendanceKeys.all, 'me', month] as const,
  list: (params: AttendanceListParams) => [...attendanceKeys.all, 'list', params] as const,
  monthMatrix: (from: string, to: string) => [...attendanceKeys.all, 'matrix', from, to] as const,
  overtime: (params: OvertimeListParams) => [...attendanceKeys.all, 'overtime', params] as const,
};

export function useMyMonthlyAttendance(month: string, enabled = true) {
  return useQuery({
    queryKey: attendanceKeys.myMonth(month),
    queryFn: () => getMyMonthlyAttendanceApi(month),
    enabled,
  });
}

export function useAttendanceList(params: AttendanceListParams, enabled = true) {
  return useQuery({
    queryKey: attendanceKeys.list(params),
    queryFn: () => listAttendanceApi(params),
    enabled,
  });
}

export function useMonthAttendanceMatrix(from: string, to: string, enabled = true) {
  return useQuery({
    queryKey: attendanceKeys.monthMatrix(from, to),
    queryFn: () => listAllMonthAttendanceApi(from, to),
    enabled,
  });
}

export function useOvertimeList(params: OvertimeListParams, enabled = true) {
  return useQuery({
    queryKey: attendanceKeys.overtime(params),
    queryFn: () => listOvertimeApi(params),
    enabled,
  });
}

export function useCheckIn() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (note?: string | null) => checkInApi(note),
    onSuccess: () => qc.invalidateQueries({ queryKey: attendanceKeys.all }),
  });
}

export function useCheckOut() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (breakMinutes: number) => checkOutApi(breakMinutes),
    onSuccess: () => qc.invalidateQueries({ queryKey: attendanceKeys.all }),
  });
}

export function useSubmitAttendanceRequest() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: AttendanceRequestCreatePayload) => submitAttendanceRequestApi(payload),
    onSuccess: () => qc.invalidateQueries({ queryKey: attendanceKeys.all }),
  });
}

export function useUpsertAttendance() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({
      employeeId,
      workDate,
      payload,
    }: {
      employeeId: number;
      workDate: string;
      payload: UpsertAttendancePayload;
    }) => upsertAttendanceApi(employeeId, workDate, payload),
    onSuccess: () => qc.invalidateQueries({ queryKey: attendanceKeys.all }),
  });
}

export function useBulkAttendance() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (payload: BulkAttendancePayload) => bulkAttendanceApi(payload),
    onSuccess: () => qc.invalidateQueries({ queryKey: attendanceKeys.all }),
  });
}

export function useApproveAttendance() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, note }: { id: number; note?: string | null }) =>
      approveAttendanceApi(id, note),
    onSuccess: () => qc.invalidateQueries({ queryKey: attendanceKeys.all }),
  });
}

export function useRejectAttendance() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, reason }: { id: number; reason: string }) => rejectAttendanceApi(id, reason),
    onSuccess: () => qc.invalidateQueries({ queryKey: attendanceKeys.all }),
  });
}

export function useDecideOvertime() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, payload }: { id: number; payload: OvertimeDecisionPayload }) =>
      decideOvertimeApi(id, payload),
    onSuccess: () => qc.invalidateQueries({ queryKey: attendanceKeys.all }),
  });
}
