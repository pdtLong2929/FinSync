export interface AdminLoginResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  userId: string;
  email: string;
  displayName: string | null;
  role: string;
}

export interface BatchRunItem {
  id: string;
  runType: string;
  status: string;
  eligibleCount: number;
  sentCount: number;
  skippedCount: number;
  failedCount: number;
  triggeredBy: string;
  startedAt: string;
  finishedAt: string | null;
}

export interface AdminOverviewResponse {
  totalUsers: number;
  activeUsers: number;
  lockedUsers: number;
  totalSharedGroups: number;
  totalTransactions: number;
  systemHealth: string;
  baseCurrency: string;
  usdToVndRate: number;
  latestRateUpdatedAt: string | null;
  recentBatchRuns: BatchRunItem[];
}

export interface AdminUserSummary {
  id: string;
  userCode: string;
  email: string;
  displayName: string | null;
  phoneNumber: string | null;
  role: string;
  status: 'ACTIVE' | 'LOCKED';
  defaultCurrency: string;
  walletCount: number;
  groupCount: number;
  transactionCount: number;
  lockedAt: string | null;
  lockReason: string | null;
  lastLoginAt: string | null;
  createdAt: string;
}

export interface AdminAuditLogItem {
  id: string;
  adminUserId: string | null;
  adminEmail: string | null;
  attemptedEmail: string | null;
  action: string;
  targetUserId: string | null;
  targetUserEmail: string | null;
  categoryId: string | null;
  categoryName: string | null;
  reason: string | null;
  details: string | null;
  remoteIp: string | null;
  createdAt: string;
}

export interface AdminUserDetailResponse {
  user: AdminUserSummary;
  recentAuditEvents: AdminAuditLogItem[];
}

export interface AdminUserPageResponse {
  content: AdminUserSummary[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AdminCategoryItem {
  id: string;
  name: string;
  type: 'EXPENSE' | 'INCOME';
  iconKey: string;
  colorKey: string;
  archived: boolean;
  archivedAt: string | null;
  usageCount: number;
  version: number;
}

export interface ExchangeRateItem {
  id: string;
  baseCurrency: string;
  quoteCurrency: string;
  rate: number;
  createdAt: string;
}

export interface AdminTaxonomiesResponse {
  baseCurrency: string;
  currentRate: ExchangeRateItem;
  rateHistory: ExchangeRateItem[];
  categories: AdminCategoryItem[];
}

export interface AdminAuditLogPageResponse {
  content: AdminAuditLogItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}
