import { apiClient } from '../../api/client';

export type EmploymentType = 'OFFICIAL' | 'SEASONAL';
export type EmployeeStatus = 'ACTIVE' | 'INACTIVE';
export type PayType = 'MONTHLY' | 'DAILY' | 'HOURLY';

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalItems: number | null;
  totalPages: number | null;
}

export interface EmployeeSummary {
  id: number;
  code: string;
  fullName: string;
  phone: string | null;
  position: string | null;
  employmentType: EmploymentType;
  status: EmployeeStatus;
  hiredOn: string | null;
  createdAt: string;
}

export interface EmployeeDetail extends EmployeeSummary {
  leftOn: string | null;
  note: string | null;
  updatedAt: string;
}

export interface PayRate {
  id: number;
  employeeId: number;
  payType: PayType;
  amount: number;
  effectiveFrom: string;
  effectiveTo: string | null;
  createdAt: string;
}

export interface EmployeeListParams {
  status?: EmployeeStatus | '';
  employmentType?: EmploymentType | '';
  q?: string;
  page?: number;
  size?: number;
  sort?: string;
}

export interface CreateEmployeePayload {
  code: string;
  fullName: string;
  phone?: string | null;
  position?: string | null;
  employmentType: EmploymentType;
  hiredOn?: string | null;
  note?: string | null;
}

export interface UpdateEmployeePayload {
  fullName?: string;
  phone?: string | null;
  position?: string | null;
  employmentType?: EmploymentType;
  status?: EmployeeStatus;
  hiredOn?: string | null;
  leftOn?: string | null;
  note?: string | null;
}

export interface CreatePayRatePayload {
  payType: PayType;
  amount: number;
  effectiveFrom: string;
  effectiveTo?: string | null;
}

export async function listEmployeesApi(
  params: EmployeeListParams,
): Promise<PageResponse<EmployeeSummary>> {
  const query: Record<string, string | number> = {
    page: params.page ?? 0,
    size: params.size ?? 20,
    sort: params.sort ?? 'createdAt,desc',
  };
  if (params.status) query.status = params.status;
  if (params.employmentType) query.employmentType = params.employmentType;
  if (params.q?.trim()) query.q = params.q.trim();

  const { data } = await apiClient.get<PageResponse<EmployeeSummary>>('/employees', {
    params: query,
  });
  return data;
}

export async function getEmployeeApi(id: number): Promise<EmployeeDetail> {
  const { data } = await apiClient.get<EmployeeDetail>(`/employees/${id}`);
  return data;
}

export async function createEmployeeApi(payload: CreateEmployeePayload): Promise<EmployeeDetail> {
  const { data } = await apiClient.post<EmployeeDetail>('/employees', payload);
  return data;
}

export async function updateEmployeeApi(
  id: number,
  payload: UpdateEmployeePayload,
): Promise<EmployeeDetail> {
  const { data } = await apiClient.patch<EmployeeDetail>(`/employees/${id}`, payload);
  return data;
}

export async function listPayRatesApi(employeeId: number): Promise<PayRate[]> {
  const { data } = await apiClient.get<PayRate[]>(`/employees/${employeeId}/pay-rates`);
  return data;
}

export async function addPayRateApi(
  employeeId: number,
  payload: CreatePayRatePayload,
): Promise<PayRate> {
  const { data } = await apiClient.post<PayRate>(`/employees/${employeeId}/pay-rates`, payload);
  return data;
}

