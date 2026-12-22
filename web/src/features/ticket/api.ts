import { apiClient } from '../../api/client';
import { type PageResponse } from '../employee/api';

export type TicketStatus =
  | 'NEW'
  | 'ASSIGNED'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'CLOSED'
  | 'CANCELLED';

export type AssignmentRole = 'LEAD' | 'HELPER';
export type TicketItemType = 'LABOR' | 'PART';
export type PaymentMethod = 'CASH' | 'TRANSFER';

export const TICKET_STATUS_LABEL: Record<TicketStatus, string> = {
  NEW: 'Mới tạo',
  ASSIGNED: 'Đã gán thợ',
  IN_PROGRESS: 'Đang sửa',
  COMPLETED: 'Hoàn thành',
  CLOSED: 'Đã đóng',
  CANCELLED: 'Đã hủy',
};

export interface TicketSummary {
  id: number;
  code: string;
  customerId: number;
  customerName: string;
  customerPhone: string | null;
  deviceType: string;
  deviceBrand: string | null;
  deviceModel: string | null;
  status: TicketStatus;
  scheduledAt: string | null;
  completedAt: string | null;
  totalAmount: number;
  paidAmount: number;
  debtAmount: number;
  warrantyUntil: string | null;
  createdAt: string;
}

export interface TicketDetail extends TicketSummary {
  problemDescription: string;
  serviceAddress: string | null;
  laborTotal: number;
  partsTotal: number;
  discount: number;
  vatRate: number;
  vatAmount: number;
  version: number;
  updatedAt: string;
  assignments: Array<{
    id: number;
    employeeId: number;
    employeeName: string;
    role: AssignmentRole;
    commissionShare: number;
  }>;
  items: Array<{
    id: number;
    itemType: TicketItemType;
    partId: number | null;
    name: string;
    quantity: number;
    unitPrice: number;
    amount: number;
  }>;
  payments: Array<{
    id: number;
    amount: number;
    method: PaymentMethod;
    paidAt: string;
    receivedBy: number;
    note: string | null;
    cancelledAt: string | null;
    cancelReason: string | null;
  }>;
  history: Array<{
    id: number;
    fromStatus: TicketStatus | null;
    toStatus: TicketStatus;
    changedBy: number;
    changedAt: string;
    note: string | null;
  }>;
  allowedNextStatuses: TicketStatus[];
}

export interface TicketListParams {
  status?: TicketStatus | '';
  technicianId?: number | '';
  customerId?: number;
  from?: string;
  to?: string;
  hasDebt?: boolean | '';
  q?: string;
  page?: number;
  size?: number;
  sort?: string;
}

export interface CreateTicketPayload {
  customerId: number;
  deviceType: string;
  deviceBrand?: string | null;
  deviceModel?: string | null;
  problemDescription: string;
  serviceAddress?: string | null;
  scheduledAt?: string | null;
  warrantyUntil?: string | null;
}

export async function listTicketsApi(
  params: TicketListParams,
): Promise<PageResponse<TicketSummary>> {
  const query: Record<string, string | number | boolean> = {
    page: params.page ?? 0,
    size: params.size ?? 20,
    sort: params.sort ?? 'createdAt,desc',
  };
  if (params.status) query.status = params.status;
  if (params.technicianId) query.technicianId = params.technicianId;
  if (params.customerId) query.customerId = params.customerId;
  if (params.from) query.from = params.from;
  if (params.to) query.to = params.to;
  if (params.hasDebt !== '' && params.hasDebt !== undefined) query.hasDebt = params.hasDebt;
  if (params.q?.trim()) query.q = params.q.trim();

  const { data } = await apiClient.get<PageResponse<TicketSummary>>('/tickets', { params: query });
  return data;
}

export async function listCustomerTicketsApi(
  customerId: number,
  page = 0,
  size = 20,
): Promise<PageResponse<TicketSummary>> {
  const { data } = await apiClient.get<PageResponse<TicketSummary>>(
    `/customers/${customerId}/tickets`,
    { params: { page, size } },
  );
  return data;
}

export async function getTicketApi(id: number): Promise<TicketDetail> {
  const { data } = await apiClient.get<TicketDetail>(`/tickets/${id}`);
  return data;
}

export async function createTicketApi(payload: CreateTicketPayload): Promise<TicketDetail> {
  const { data } = await apiClient.post<TicketDetail>('/tickets', payload);
  return data;
}

export async function assignTicketApi(
  id: number,
  assignments: Array<{ employeeId: number; role: AssignmentRole; commissionShare: number }>,
): Promise<TicketDetail> {
  const { data } = await apiClient.post<TicketDetail>(`/tickets/${id}/assignments`, { assignments });
  return data;
}

export async function transitionTicketApi(
  id: number,
  to: TicketStatus,
  note?: string | null,
): Promise<TicketDetail> {
  const { data } = await apiClient.post<TicketDetail>(`/tickets/${id}/transitions`, {
    to,
    note: note || null,
  });
  return data;
}

export async function replaceTicketItemsApi(
  id: number,
  items: Array<{
    itemType: TicketItemType;
    partId?: number | null;
    name: string;
    quantity: number;
    unitPrice: number;
  }>,
  discount?: number,
  vatRate?: number,
): Promise<TicketDetail> {
  const { data } = await apiClient.put<TicketDetail>(`/tickets/${id}/items`, {
    items,
    discount,
    vatRate,
  });
  return data;
}

export async function addTicketPaymentApi(
  id: number,
  payload: { amount: number; method: PaymentMethod; note?: string | null },
): Promise<TicketDetail> {
  const { data } = await apiClient.post<TicketDetail>(`/tickets/${id}/payments`, payload);
  return data;
}

export async function cancelTicketPaymentApi(
  ticketId: number,
  paymentId: number,
  reason: string,
): Promise<TicketDetail> {
  const { data } = await apiClient.post<TicketDetail>(
    `/tickets/${ticketId}/payments/${paymentId}/cancel`,
    { reason },
  );
  return data;
}

export async function downloadTicketReceiptPdfApi(id: number): Promise<Blob> {
  const { data } = await apiClient.get<Blob>(`/tickets/${id}/receipt.pdf`, {
    responseType: 'blob',
    headers: {
      Accept: 'application/pdf',
    },
  });
  return data;
}
