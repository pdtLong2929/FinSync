import type {
  AdminAuditLogPageResponse,
  AdminCategoryItem,
  AdminLoginResponse,
  AdminOverviewResponse,
  AdminTaxonomiesResponse,
  AdminUserDetailResponse,
  AdminUserPageResponse,
  AdminUserSummary,
  BatchRunItem,
  ExchangeRateItem,
} from './types';

export class ApiError extends Error {
  status: number;
  code: string;
  retryAfterSeconds?: number;
  usageCount?: number;

  constructor(
    status: number,
    code: string,
    message: string,
    extra?: { retryAfterSeconds?: number; usageCount?: number },
  ) {
    super(message);
    this.status = status;
    this.code = code;
    this.retryAfterSeconds = extra?.retryAfterSeconds;
    this.usageCount = extra?.usageCount;
  }
}

const API_BASE = (import.meta.env.VITE_API_BASE_URL as string | undefined) || '/api';

async function request<T>(
  path: string,
  options: RequestInit = {},
  token?: string | null,
): Promise<T> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...((options.headers as Record<string, string> | undefined) || {}),
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  const res = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
  });

  if (res.status === 204) {
    return undefined as T;
  }

  let data: Record<string, unknown> = {};
  const text = await res.text();
  if (text) {
    try {
      data = JSON.parse(text) as Record<string, unknown>;
    } catch {
      data = { message: text };
    }
  }

  if (!res.ok) {
    const code = typeof data.error === 'string' ? data.error : `HTTP_${res.status}`;
    const message =
      (typeof data.message === 'string' && data.message) ||
      (typeof data.detail === 'string' && data.detail) ||
      `Request failed (${res.status})`;
    throw new ApiError(res.status, code, message, {
      retryAfterSeconds:
        typeof data.retryAfterSeconds === 'number' ? data.retryAfterSeconds : undefined,
      usageCount: typeof data.usageCount === 'number' ? data.usageCount : undefined,
    });
  }

  return data as T;
}

export const adminApi = {
  login(email: string, password: string) {
    return request<AdminLoginResponse>('/v1/auth/admin-login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    });
  },
  overview(token: string) {
    return request<AdminOverviewResponse>('/v1/admin/overview', {}, token);
  },
  listUsers(token: string, params: { query?: string; status?: string; page?: number; size?: number }) {
    const sp = new URLSearchParams();
    if (params.query) sp.set('query', params.query);
    if (params.status && params.status !== 'ALL') sp.set('status', params.status);
    sp.set('page', String(params.page ?? 0));
    sp.set('size', String(params.size ?? 20));
    return request<AdminUserPageResponse>(`/v1/admin/users?${sp.toString()}`, {}, token);
  },
  userDetail(token: string, userId: string) {
    return request<AdminUserDetailResponse>(`/v1/admin/users/${userId}`, {}, token);
  },
  updateUserStatus(token: string, userId: string, status: 'LOCKED' | 'ACTIVE', reason: string) {
    return request<AdminUserSummary>(
      `/v1/admin/users/${userId}/status`,
      { method: 'PATCH', body: JSON.stringify({ status, reason }) },
      token,
    );
  },
  taxonomies(token: string) {
    return request<AdminTaxonomiesResponse>('/v1/admin/taxonomies', {}, token);
  },
  createCategory(
    token: string,
    payload: { name: string; type: 'EXPENSE' | 'INCOME'; iconKey: string; colorKey: string },
  ) {
    return request<AdminCategoryItem>(
      '/v1/admin/categories',
      { method: 'POST', body: JSON.stringify(payload) },
      token,
    );
  },
  archiveCategory(token: string, categoryId: string) {
    return request<AdminCategoryItem>(
      `/v1/admin/categories/${categoryId}/archive`,
      { method: 'POST' },
      token,
    );
  },
  restoreCategory(token: string, categoryId: string) {
    return request<AdminCategoryItem>(
      `/v1/admin/categories/${categoryId}/restore`,
      { method: 'POST' },
      token,
    );
  },
  deleteCategory(token: string, categoryId: string) {
    return request<void>(`/v1/admin/categories/${categoryId}`, { method: 'DELETE' }, token);
  },
  updateExchangeRate(token: string, rate: number) {
    return request<ExchangeRateItem>(
      '/v1/admin/exchange-rate',
      { method: 'PUT', body: JSON.stringify({ rate }) },
      token,
    );
  },
  auditLogs(token: string, page = 0, size = 20) {
    return request<AdminAuditLogPageResponse>(
      `/v1/admin/audit-logs?page=${page}&size=${size}`,
      {},
      token,
    );
  },
  triggerBatchSweep(token: string) {
    return request<BatchRunItem>(
      '/v1/admin/batches/budget-debt-sweep',
      { method: 'POST' },
      token,
    );
  },
};
