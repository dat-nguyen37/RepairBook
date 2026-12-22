import { apiClient } from '../../api/client';
import { type PageResponse, type PayType } from '../employee/api';

export type PayrollPeriodStatus = 'OPEN' | 'LOCKED' | 'PAID';
export type AdjustmentType = 'BONUS' | 'PENALTY' | 'ADVANCE';
export type PayslipLineType =
  | 'BASE'
  | 'EXTRA_DAYS'
  | 'OVERTIME'
  | 'COMMISSION'
  | 'BONUS'
  | 'PENALTY'
  | 'ADVANCE'
  | 'REIMBURSEMENT';

export const PAY_TYPE_LABEL: Record<PayType, string> = {
  MONTHLY: 'Theo tháng',
  DAILY: 'Theo ngày',
  HOURLY: 'Theo giờ',
};

export const PAYROLL_STATUS_LABEL: Record<PayrollPeriodStatus, string> = {
  OPEN: 'Đang mở',
  LOCKED: 'Đã chốt',
  PAID: 'Đã trả lương',
};

export const ADJUSTMENT_TYPE_LABEL: Record<AdjustmentType, string> = {
  BONUS: 'Thưởng (+)',
  PENALTY: 'Phạt (−)',
  ADVANCE: 'Ứng lương (−)',
};

export const LINE_TYPE_LABEL: Record<PayslipLineType, string> = {
  BASE: 'Lương cơ bản',
  EXTRA_DAYS: 'Công vượt',
  OVERTIME: 'Làm thêm',
  COMMISSION: 'Hoa hồng',
  BONUS: 'Thưởng',
  PENALTY: 'Phạt',
  ADVANCE: 'Ứng lương',
  REIMBURSEMENT: 'Hoàn ứng',
};

export interface PayrollPeriod {
  id: number;
  year: number;
  month: number;
  status: PayrollPeriodStatus;
  standardWorkdays: number;
  standardHours: number;
  extraDayMultiplier: number;
  lockedAt: string | null;
  paidAt: string | null;
  createdAt: string;
}

export interface PayslipLine {
  id: number | null;
  lineType: PayslipLineType;
  description: string;
  quantity: number | null;
  unitAmount: number | null;
  amount: number;
  refType: string | null;
  refId: number | null;
}

export interface Payslip {
  id: number | null;
  periodId: number;
  year: number;
  month: number;
  employeeId: number;
  employeeCode: string;
  employeeName: string;
  payType: PayType;
  rateAmount: number;
  standardWorkdays: number;
  standardWorkdaysOverride: number | null;
  regularMinutes: number;
  paidOvertimeMinutes: number;
  grossAmount: number;
  deductionAmount: number;
  netAmount: number;
  status: string;
  lines: PayslipLine[];
}

export interface PayrollPreview {
  period: PayrollPeriod;
  pendingOvertimeCount: number;
  totalGross: number;
  totalDeduction: number;
  totalNet: number;
  payslips: Payslip[];
}

export async function listPayrollPeriodsApi(
  page = 0,
  size = 20,
): Promise<PageResponse<PayrollPeriod>> {
  const { data } = await apiClient.get<PageResponse<PayrollPeriod>>('/payroll/periods', {
    params: { page, size },
  });
  return data;
}

export async function createPayrollPeriodApi(payload: {
  year: number;
  month: number;
  standardWorkdays: number;
}): Promise<PayrollPeriod> {
  const { data } = await apiClient.post<PayrollPeriod>('/payroll/periods', payload);
  return data;
}

export async function getPayrollPreviewApi(periodId: number): Promise<PayrollPreview> {
  const { data } = await apiClient.get<PayrollPreview>(`/payroll/periods/${periodId}/preview`);
  return data;
}

export async function updateStandardWorkdaysApi(
  periodId: number,
  standardWorkdays: number,
): Promise<PayrollPeriod> {
  const { data } = await apiClient.put<PayrollPeriod>(
    `/payroll/periods/${periodId}/standard-workdays`,
    { standardWorkdays },
  );
  return data;
}

export async function overrideEmployeeWorkdaysApi(
  periodId: number,
  employeeId: number,
  standardWorkdaysOverride: number | null,
): Promise<void> {
  await apiClient.put(`/payroll/periods/${periodId}/employees/${employeeId}/standard-workdays`, {
    standardWorkdaysOverride,
  });
}

export async function addAdjustmentApi(
  periodId: number,
  payload: { employeeId: number; type: AdjustmentType; amount: number; reason: string },
): Promise<void> {
  await apiClient.post(`/payroll/periods/${periodId}/adjustments`, payload);
}

export async function deleteAdjustmentApi(adjustmentId: number): Promise<void> {
  await apiClient.delete(`/payroll/adjustments/${adjustmentId}`);
}

export async function lockPayrollPeriodApi(periodId: number): Promise<PayrollPreview> {
  const { data } = await apiClient.post<PayrollPreview>(`/payroll/periods/${periodId}/lock`);
  return data;
}

export async function unlockPayrollPeriodApi(
  periodId: number,
  reason: string,
): Promise<PayrollPeriod> {
  const { data } = await apiClient.post<PayrollPeriod>(`/payroll/periods/${periodId}/unlock`, {
    reason,
  });
  return data;
}

export async function payPayrollPeriodApi(periodId: number): Promise<PayrollPeriod> {
  const { data } = await apiClient.post<PayrollPeriod>(`/payroll/periods/${periodId}/pay`);
  return data;
}

export async function getMyPayslipsApi(): Promise<Payslip[]> {
  const { data } = await apiClient.get<Payslip[]>('/payroll/me/payslips');
  return data;
}

export async function downloadPayslipPdfApi(periodId: number, employeeId: number): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(
    `/payroll/periods/${periodId}/payslips/${employeeId}/pdf`,
    { responseType: 'blob' },
  );
  return data;
}

export async function exportPayrollCsvApi(periodId: number): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(`/payroll/periods/${periodId}/export`, {
    responseType: 'blob',
  });
  return data;
}
