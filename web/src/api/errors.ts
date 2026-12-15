export interface FieldErrorDetail {
  field: string;
  message: string;
}

export interface ProblemDetail {
  type?: string;
  title: string;
  status: number;
  detail: string;
  code: string;
  errors?: FieldErrorDetail[];
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly detail: string;
  readonly errors: FieldErrorDetail[];

  constructor(problem: ProblemDetail) {
    super(problem.detail || problem.title || 'Đã xảy ra lỗi khi gọi máy chủ.');
    this.name = 'ApiError';
    this.status = problem.status;
    this.code = problem.code;
    this.detail = problem.detail;
    this.errors = problem.errors ?? [];
  }
}

export function normalizeApiError(error: unknown): ApiError {
  if (error instanceof ApiError) {
    return error;
  }

  if (typeof error === 'object' && error !== null && 'response' in error) {
    const response = (error as { response?: { status?: number; data?: Partial<ProblemDetail> } }).response;
    if (response) {
      const data = response.data;
      return new ApiError({
        type: data?.type,
        title: data?.title ?? 'Lỗi yêu cầu',
        status: data?.status ?? response.status ?? 500,
        detail: data?.detail ?? 'Không thể xử lý yêu cầu. Vui lòng thử lại.',
        code: data?.code ?? 'HTTP_ERROR',
        errors: data?.errors,
      });
    }
  }

  return new ApiError({
    title: 'Lỗi kết nối',
    status: 0,
    detail: 'Không thể kết nối tới máy chủ. Vui lòng kiểm tra mạng hoặc trạng thái backend.',
    code: 'NETWORK_ERROR',
  });
}
