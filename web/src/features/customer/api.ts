import { apiClient } from '../../api/client';
import { type PageResponse } from '../employee/api';

export type CustomerStatus = 'ACTIVE' | 'INACTIVE';

export interface Customer {
  id: number;
  name: string;
  phone: string | null;
  address: string | null;
  note: string | null;
  status: CustomerStatus;
  ticketCount: number;
  totalPaid: number;
  totalDebt: number;
  createdAt: string;
  updatedAt: string;
}

export interface CreateCustomerResponse {
  customer: Customer;
  duplicatePhoneWarning: boolean;
  warningMessage: string | null;
  duplicateCustomers: Array<{ id: number; name: string; phone: string | null }>;
}

export interface CustomerListParams {
  status?: CustomerStatus | '';
  q?: string;
  page?: number;
  size?: number;
  sort?: string;
}

export interface CreateCustomerPayload {
  name: string;
  phone?: string | null;
  address?: string | null;
  note?: string | null;
}

export interface UpdateCustomerPayload extends Partial<CreateCustomerPayload> {
  status?: CustomerStatus;
}

export async function listCustomersApi(
  params: CustomerListParams,
): Promise<PageResponse<Customer>> {
  const query: Record<string, string | number> = {
    page: params.page ?? 0,
    size: params.size ?? 20,
    sort: params.sort ?? 'createdAt,desc',
  };
  if (params.status) query.status = params.status;
  if (params.q?.trim()) query.q = params.q.trim();

  const { data } = await apiClient.get<PageResponse<Customer>>('/customers', { params: query });
  return data;
}

export async function getCustomerApi(id: number): Promise<Customer> {
  const { data } = await apiClient.get<Customer>(`/customers/${id}`);
  return data;
}

export async function createCustomerApi(
  payload: CreateCustomerPayload,
): Promise<CreateCustomerResponse> {
  const { data } = await apiClient.post<CreateCustomerResponse>('/customers', payload);
  return data;
}

export async function updateCustomerApi(
  id: number,
  payload: UpdateCustomerPayload,
): Promise<Customer> {
  const { data } = await apiClient.patch<Customer>(`/customers/${id}`, payload);
  return data;
}
