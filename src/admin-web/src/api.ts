export type Profile = { id: string; email: string; displayName: string; role: 'ADMIN' | 'USER' };
export type User = Profile & { status: 'ACTIVE' | 'LOCKED'; lockReason: string | null };
export type Page<T> = { content: T[]; page: number; totalPages: number; totalElements: number };
export type CategoryType = 'INCOME' | 'EXPENSE';
export type CategoryFields = { name: string; iconKey: string; colorKey: string };
export type Category = CategoryFields & { id: string; type: CategoryType; archived: boolean; version: number };
export type Currency = 'VND' | 'USD';
export type RateFields = { baseCurrency: Currency; targetCurrency: Currency; rate: string; source: string; note: string };
export type Rate = RateFields & { id: string; effectiveAt: string };
export type RateOverview = { currentRates: Rate[]; history: Rate[] };
export type Telemetry = Record<
  'totalUsers' | 'activeUsers' | 'lockedUsers' | 'adminUsers' | 'activeSessions' |
  'totalCategories' | 'activeCategories' | 'archivedCategories' | 'totalPersonalWallets' |
  'activePersonalTransactions' | 'totalGroups' | 'activeGroups' | 'totalGroupExpenses' |
  'totalSettlements' | 'totalBudgets' | 'totalSavingsGoals', number>;

type Tokens = { accessToken: string; refreshToken: string };

export class ApiError extends Error {
  constructor(public status: number, message: string) {
    super(message);
  }
}

async function request<T>(path: string, method: string, token?: string, data?: object): Promise<T> {
  const headers = new Headers({ Accept: 'application/json' });
  if (token) headers.set('Authorization', `Bearer ${token}`);
  if (data) headers.set('Content-Type', 'application/json');
  const response = await fetch(`/api/v1/${path}`, {
    method, headers, body: data ? JSON.stringify(data) : undefined,
    redirect: 'error', cache: 'no-store', signal: AbortSignal.timeout(120_000),
  });
  if (!response.ok) {
    const problem = await response.json().catch(() => null) as { message?: string } | null;
    throw new ApiError(response.status, problem?.message || `Request failed (HTTP ${response.status}).`);
  }
  return (response.status === 204 ? undefined : await response.json()) as T;
}

export class AdminApi {
  private tokens: Tokens | null = null;
  private renewal: Promise<Tokens> | null = null;
  private generation = 0;
  constructor(private onSessionLost: () => void) {}

  async signIn(email: string, password: string): Promise<Profile> {
    const tokens = await request<Tokens>('auth/login', 'POST', undefined, {
      email: email.trim(), password, rememberMe: false, clientType: 'ADMIN_WEB', deviceLabel: 'FinSync Admin',
    });
    try {
      const profile = await request<Profile>('users/me', 'GET', tokens.accessToken);
      if (profile.role !== 'ADMIN') throw new ApiError(403, 'This account does not have administrator access.');
      this.tokens = tokens;
      return profile;
    } catch (failure) {
      await request('auth/logout', 'POST', tokens.accessToken).catch(() => undefined);
      throw failure;
    }
  }

  async signOut(): Promise<void> {
    const renewal = this.renewal;
    const tokens = this.tokens;
    this.tokens = null;
    this.generation++;
    const latest = renewal ? await renewal.catch(() => tokens) : tokens;
    if (latest) await request('auth/logout', 'POST', latest.accessToken);
  }

  private async authorized<T>(path: string, method = 'GET', data?: object): Promise<T> {
    const initial = this.tokens;
    const generation = this.generation;
    if (!initial) throw new ApiError(401, 'Sign in to continue.');
    const ensureSession = () => {
      if (this.generation !== generation) throw new ApiError(401, 'This session has ended.');
    };
    try {
      const result = await request<T>(path, method, initial.accessToken, data);
      ensureSession();
      return result;
    } catch (failure) {
      if (!(failure instanceof ApiError) || failure.status !== 401) throw failure;
      ensureSession();
      try {
        if (this.tokens === initial && !this.renewal) {
          this.renewal = request<Tokens>('auth/refresh', 'POST', undefined, { refreshToken: initial.refreshToken })
            .then((next) => {
              if (this.generation === generation) this.tokens = next;
              return next;
            }).finally(() => { this.renewal = null; });
        }
        const latest = this.renewal ? await this.renewal : this.tokens;
        ensureSession();
        if (!latest) throw new ApiError(401, 'This session has ended.');
        const result = await request<T>(path, method, latest.accessToken, data);
        ensureSession();
        return result;
      } catch (retryFailure) {
        if (this.generation === generation && retryFailure instanceof ApiError &&
            [401, 403].includes(retryFailure.status)) {
          this.tokens = null;
          this.generation++;
          this.onSessionLost();
        }
        throw retryFailure;
      }
    }
  }

  users(query: string, status: string, page: number) {
    const params = new URLSearchParams({ query, page: String(page), size: '15' });
    if (status) params.set('status', status);
    return this.authorized<Page<User>>(`admin/users?${params}`);
  }
  changeLock(id: string, lock: boolean, reason: string) {
    return this.authorized<User>(`admin/users/${encodeURIComponent(id)}/${lock ? 'lock' : 'unlock'}`, 'POST', { reason });
  }
  categories() { return this.authorized<Category[]>('admin/categories?includeArchived=true'); }
  createCategory(fields: CategoryFields & { type: CategoryType }) {
    return this.authorized<Category>('admin/categories', 'POST', fields);
  }
  editCategory(category: Category, fields: CategoryFields) {
    return this.authorized<Category>(`admin/categories/${encodeURIComponent(category.id)}`, 'PATCH', { ...fields, version: category.version });
  }
  archiveCategory(category: Category) {
    return this.authorized<Category>(`admin/categories/${encodeURIComponent(category.id)}/${category.archived ? 'restore' : 'archive'}`, 'POST');
  }
  rates() { return this.authorized<RateOverview>('admin/exchange-rates'); }
  saveRate(fields: RateFields) { return this.authorized<Rate>('admin/exchange-rates', 'PUT', fields); }
  telemetry() { return this.authorized<Telemetry>('admin/telemetry'); }
}
