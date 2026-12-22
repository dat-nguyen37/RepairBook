import { apiClient } from '../../api/client';
import { type PageResponse } from '../employee/api';

export type ExpenseStatus = 'SUBMITTED' | 'APPROVED' | 'REJECTED' | 'CANCELLED';
export type ExpenseSource = 'SELF' | 'MANAGER';

export const EXPENSE_STATUS_LABEL: Record<ExpenseStatus, string> = {
  SUBMITTED: 'Chờ duyệt',
  APPROVED: 'Đã duyệt',
  REJECTED: 'Từ chối',
  CANCELLED: 'Đã hủy',
};

export const EXPENSE_SOURCE_LABEL: Record<ExpenseSource, string> = {
  SELF: 'Nhân viên gửi',
  MANAGER: 'Quản lý tạo hộ',
};

export interface ExpenseSummary {
  id: number;
  code: string;
  employeeId: number;
  employeeCode: string;
  employeeName: string;
  ticketId: number | null;
  ticketCode: string | null;
  description: string;
  amount: number;
  spentOn: string;
  status: ExpenseStatus;
  source: ExpenseSource;
  submittedBy: number;
  decidedBy: number | null;
  decidedAt: string | null;
  rejectReason: string | null;
  payrollPeriodId: number | null;
  attachmentCount: number;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface ExpenseAttachment {
  id: number;
  originalName: string;
  contentType: string;
  sizeBytes: number;
  hasThumbnail: boolean;
  createdAt: string;
}

export interface ExpenseDetail {
  claim: ExpenseSummary;
  attachments: ExpenseAttachment[];
}

export interface ExpenseListParams {
  status?: ExpenseStatus | '';
  employeeId?: number | '';
  from?: string;
  to?: string;
  page?: number;
  size?: number;
  sort?: string;
}

export interface CreateExpensePayload {
  description: string;
  amount: number;
  spentOn: string;
  ticketId?: number | null;
  employeeId?: number | null;
  autoApprove?: boolean;
  files?: File[];
}

export async function listExpenseClaimsApi(
  params: ExpenseListParams,
): Promise<PageResponse<ExpenseSummary>> {
  const query: Record<string, string | number> = {
    page: params.page ?? 0,
    size: params.size ?? 20,
    sort: params.sort ?? 'createdAt,desc',
  };
  if (params.status) query.status = params.status;
  if (params.employeeId) query.employeeId = params.employeeId;
  if (params.from) query.from = params.from;
  if (params.to) query.to = params.to;

  const { data } = await apiClient.get<PageResponse<ExpenseSummary>>('/expense-claims', {
    params: query,
  });
  return data;
}

export async function getExpenseClaimApi(id: number): Promise<ExpenseDetail> {
  const { data } = await apiClient.get<ExpenseDetail>(`/expense-claims/${id}`);
  return data;
}

export async function createExpenseClaimApi(payload: CreateExpensePayload): Promise<ExpenseDetail> {
  const formData = new FormData();
  formData.append('description', payload.description);
  formData.append('amount', String(Math.round(payload.amount)));
  formData.append('spentOn', payload.spentOn);
  if (payload.ticketId) formData.append('ticketId', String(payload.ticketId));
  if (payload.employeeId) formData.append('employeeId', String(payload.employeeId));
  if (payload.autoApprove) formData.append('autoApprove', 'true');
  for (const file of payload.files ?? []) {
    formData.append('files', file);
  }

  const { data } = await apiClient.post<ExpenseDetail>('/expense-claims', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return data;
}

export async function addExpenseAttachmentsApi(id: number, files: File[]): Promise<ExpenseDetail> {
  const formData = new FormData();
  for (const file of files) {
    formData.append('files', file);
  }
  const { data } = await apiClient.post<ExpenseDetail>(
    `/expense-claims/${id}/attachments`,
    formData,
    { headers: { 'Content-Type': 'multipart/form-data' } },
  );
  return data;
}

export async function fetchExpenseAttachmentBlobApi(
  claimId: number,
  attachmentId: number,
  thumbnail = false,
): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(
    `/expense-claims/${claimId}/attachments/${attachmentId}`,
    {
      params: { thumbnail },
      responseType: 'blob',
    },
  );
  return data;
}

export async function approveExpenseClaimApi(id: number, version?: number): Promise<ExpenseDetail> {
  const { data } = await apiClient.post<ExpenseDetail>(`/expense-claims/${id}/approve`, {
    version: version ?? null,
  });
  return data;
}

export async function rejectExpenseClaimApi(
  id: number,
  reason: string,
  version?: number,
): Promise<ExpenseDetail> {
  const { data } = await apiClient.post<ExpenseDetail>(`/expense-claims/${id}/reject`, {
    reason,
    version: version ?? null,
  });
  return data;
}

export async function cancelExpenseClaimApi(id: number, version?: number): Promise<ExpenseDetail> {
  const { data } = await apiClient.post<ExpenseDetail>(`/expense-claims/${id}/cancel`, {
    version: version ?? null,
  });
  return data;
}
