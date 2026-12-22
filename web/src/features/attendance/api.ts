import { apiClient } from '../../api/client';
import { type PageResponse } from '../employee/api';

export type DayType = 'WORK' | 'LEAVE_PAID' | 'LEAVE_UNPAID' | 'ABSENT' | 'HOLIDAY';
export type AttendanceSource = 'SELF' | 'MANAGER' | 'REQUEST';
export type AttendanceStatus = 'CONFIRMED' | 'PENDING' | 'REJECTED';
export type OvertimeDecision = 'PENDING' | 'PAID' | 'UNPAID';

export const DAY_TYPE_LABEL: Record<DayType, string> = {
  WORK: 'Đi làm',
  LEAVE_PAID: 'Nghỉ phép có lương',
  LEAVE_UNPAID: 'Nghỉ không lương',
  ABSENT: 'Vắng',
  HOLIDAY: 'Nghỉ lễ',
};

export const DAY_TYPE_SHORT: Record<DayType, string> = {
  WORK: 'Công',
  LEAVE_PAID: 'Phép',
  LEAVE_UNPAID: 'KL',
  ABSENT: 'Vắng',
  HOLIDAY: 'Lễ',
};

export const ATTENDANCE_STATUS_LABEL: Record<AttendanceStatus, string> = {
  CONFIRMED: 'Đã xác nhận',
  PENDING: 'Chờ duyệt',
  REJECTED: 'Từ chối',
};

export const ATTENDANCE_SOURCE_LABEL: Record<AttendanceSource, string> = {
  SELF: 'Tự chấm',
  MANAGER: 'Quản lý ghi',
  REQUEST: 'Bổ sung công',
};

export const OVERTIME_DECISION_LABEL: Record<OvertimeDecision, string> = {
  PENDING: 'Chờ quyết định',
  PAID: 'Tính lương',
  UNPAID: 'Không tính lương',
};

export interface AttendanceRecord {
  id: number;
  employeeId: number;
  employeeCode: string | null;
  employeeName: string | null;
  workDate: string;
  dayType: DayType;
  checkInAt: string | null;
  checkOutAt: string | null;
  breakMinutes: number;
  workedMinutes: number;
  regularMinutes: number;
  overtimeMinutes: number;
  source: AttendanceSource;
  status: AttendanceStatus;
  requestReason: string | null;
  note: string | null;
  version: number;
}

export interface OvertimeRecord {
  id: number;
  attendanceId: number;
  employeeId: number;
  employeeCode: string | null;
  employeeName: string | null;
  workDate: string;
  minutes: number;
  decision: OvertimeDecision;
  multiplier: number | null;
  decidedAt: string | null;
  note: string | null;
}

export interface AttendanceListParams {
  from?: string;
  to?: string;
  employeeId?: number | '';
  status?: AttendanceStatus | '';
  page?: number;
  size?: number;
  sort?: string;
}

export interface OvertimeListParams {
  decision?: OvertimeDecision | '';
  employeeId?: number | '';
  from?: string;
  to?: string;
  page?: number;
  size?: number;
  sort?: string;
}

export interface AttendanceRequestCreatePayload {
  workDate: string;
  checkInAt: string;
  checkOutAt: string;
  breakMinutes: number;
  reason: string;
}

export interface UpsertAttendancePayload {
  dayType: DayType;
  checkInAt?: string | null;
  checkOutAt?: string | null;
  breakMinutes?: number;
  reason?: string | null;
  note?: string | null;
  version?: number | null;
}

export interface BulkAttendancePayload {
  workDate: string;
  employeeIds: number[];
  dayType: DayType;
  checkInAt?: string | null;
  checkOutAt?: string | null;
  breakMinutes?: number;
  note?: string | null;
}

export interface OvertimeDecisionPayload {
  decision: 'PAID' | 'UNPAID';
  multiplier?: number | null;
  note?: string | null;
}

export async function checkInApi(note?: string | null): Promise<AttendanceRecord> {
  const { data } = await apiClient.post<AttendanceRecord>('/attendance/check-in', {
    note: note || null,
  });
  return data;
}

export async function checkOutApi(breakMinutes = 0): Promise<AttendanceRecord> {
  const { data } = await apiClient.post<AttendanceRecord>('/attendance/check-out', {
    breakMinutes,
  });
  return data;
}

export async function getMyMonthlyAttendanceApi(month: string): Promise<AttendanceRecord[]> {
  const { data } = await apiClient.get<AttendanceRecord[]>('/attendance/me', {
    params: { month },
  });
  return data;
}

export async function submitAttendanceRequestApi(
  payload: AttendanceRequestCreatePayload,
): Promise<AttendanceRecord> {
  const { data } = await apiClient.post<AttendanceRecord>('/attendance/requests', payload);
  return data;
}

export async function listAttendanceApi(
  params: AttendanceListParams,
): Promise<PageResponse<AttendanceRecord>> {
  const query: Record<string, string | number> = {
    page: params.page ?? 0,
    size: params.size ?? 20,
    sort: params.sort ?? 'workDate,desc',
  };
  if (params.from) query.from = params.from;
  if (params.to) query.to = params.to;
  if (params.employeeId) query.employeeId = params.employeeId;
  if (params.status) query.status = params.status;

  const { data } = await apiClient.get<PageResponse<AttendanceRecord>>('/attendance', {
    params: query,
  });
  return data;
}

/**
 * Tải toàn bộ bản ghi chấm công của một tháng (gom qua các trang size=100) để vẽ bảng ma trận ngày × nhân viên.
 */
export async function listAllMonthAttendanceApi(
  from: string,
  to: string,
): Promise<AttendanceRecord[]> {
  const firstPage = await listAttendanceApi({ from, to, page: 0, size: 100, sort: 'workDate,asc' });
  const items = [...firstPage.items];
  const totalPages = firstPage.totalPages ?? 1;
  for (let p = 1; p < totalPages && p < 10; p += 1) {
    const next = await listAttendanceApi({ from, to, page: p, size: 100, sort: 'workDate,asc' });
    items.push(...next.items);
  }
  return items;
}

export async function upsertAttendanceApi(
  employeeId: number,
  workDate: string,
  payload: UpsertAttendancePayload,
): Promise<AttendanceRecord> {
  const { data } = await apiClient.put<AttendanceRecord>(
    `/attendance/${employeeId}/${workDate}`,
    payload,
  );
  return data;
}

export async function bulkAttendanceApi(
  payload: BulkAttendancePayload,
): Promise<AttendanceRecord[]> {
  const { data } = await apiClient.post<AttendanceRecord[]>('/attendance/bulk', payload);
  return data;
}

export async function approveAttendanceApi(id: number, note?: string | null): Promise<AttendanceRecord> {
  const { data } = await apiClient.post<AttendanceRecord>(`/attendance/${id}/approve`, {
    note: note || null,
  });
  return data;
}

export async function rejectAttendanceApi(id: number, reason: string): Promise<AttendanceRecord> {
  const { data } = await apiClient.post<AttendanceRecord>(`/attendance/${id}/reject`, {
    reason,
  });
  return data;
}

export async function listOvertimeApi(
  params: OvertimeListParams,
): Promise<PageResponse<OvertimeRecord>> {
  const query: Record<string, string | number> = {
    page: params.page ?? 0,
    size: params.size ?? 20,
    sort: params.sort ?? 'workDate,desc',
  };
  if (params.decision) query.decision = params.decision;
  if (params.employeeId) query.employeeId = params.employeeId;
  if (params.from) query.from = params.from;
  if (params.to) query.to = params.to;

  const { data } = await apiClient.get<PageResponse<OvertimeRecord>>('/overtime', {
    params: query,
  });
  return data;
}

export async function decideOvertimeApi(
  id: number,
  payload: OvertimeDecisionPayload,
): Promise<OvertimeRecord> {
  const { data } = await apiClient.post<OvertimeRecord>(`/overtime/${id}/decision`, payload);
  return data;
}
