import React, { useCallback, useEffect, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  Archive,
  CheckCircle2,
  Download,
  Eye,
  EyeOff,
  LayoutDashboard,
  Lock,
  LogOut,
  Plus,
  RefreshCw,
  Search,
  Settings2,
  Shield,
  ShieldAlert,
  Unlock,
  Users,
  X,
} from 'lucide-react';
import { adminApi, ApiError } from './api';
import type {
  AdminAuditLogItem,
  AdminCategoryItem,
  AdminLoginResponse,
  AdminOverviewResponse,
  AdminTaxonomiesResponse,
  AdminUserDetailResponse,
  AdminUserSummary,
} from './types';

type Tab = 'overview' | 'users' | 'taxonomies' | 'audit';

interface AdminSession {
  token: string;
  userId: string;
  email: string;
  displayName: string | null;
  expiresAt: string;
}

const SESSION_KEY = 'finsync_admin_session';
const COLOR_SWATCHES: Array<{ key: string; hex: string }> = [
  { key: 'amber', hex: '#f97316' },
  { key: 'violet', hex: '#8b5cf6' },
  { key: 'blue', hex: '#38bdf8' },
  { key: 'pink', hex: '#ec4899' },
  { key: 'emerald', hex: '#10b981' },
  { key: 'yellow', hex: '#eab308' },
];

function formatDate(iso: string | null): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleDateString('en-US', { month: 'short', day: '2-digit', year: 'numeric' });
}

function formatDateTime(iso: string | null): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString('en-US', {
    month: 'short',
    day: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function formatCountdown(seconds: number): string {
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

function colorHex(key: string): string {
  return COLOR_SWATCHES.find((c) => c.key === key)?.hex ?? '#8b5cf6';
}

export function App() {
  const [session, setSession] = useState<AdminSession | null>(() => {
    try {
      const raw = localStorage.getItem(SESSION_KEY) || sessionStorage.getItem(SESSION_KEY);
      if (!raw) return null;
      const parsed = JSON.parse(raw) as AdminSession;
      if (new Date(parsed.expiresAt).getTime() <= Date.now()) {
        localStorage.removeItem(SESSION_KEY);
        sessionStorage.removeItem(SESSION_KEY);
        return null;
      }
      return parsed;
    } catch {
      return null;
    }
  });
  const [tab, setTab] = useState<Tab>('overview');
  const [banner, setBanner] = useState<{ kind: 'success' | 'error'; text: string } | null>(null);

  const handleSignOut = useCallback((notice?: string) => {
    localStorage.removeItem(SESSION_KEY);
    sessionStorage.removeItem(SESSION_KEY);
    setSession(null);
    if (notice) setBanner({ kind: 'error', text: notice });
  }, []);

  // UC-ADM-01: enforce 1h JWT expiry and 15m inactivity timeout
  useEffect(() => {
    if (!session) return;
    let lastActivity = Date.now();
    const bump = () => {
      lastActivity = Date.now();
    };
    window.addEventListener('mousemove', bump);
    window.addEventListener('keydown', bump);
    window.addEventListener('click', bump);
    const timer = window.setInterval(() => {
      const exp = new Date(session.expiresAt).getTime();
      if (Date.now() >= exp || Date.now() - lastActivity >= 15 * 60 * 1000) {
        handleSignOut('Your administrative session has expired.');
      }
    }, 10_000);
    return () => {
      window.removeEventListener('mousemove', bump);
      window.removeEventListener('keydown', bump);
      window.removeEventListener('click', bump);
      window.clearInterval(timer);
    };
  }, [session, handleSignOut]);

  if (!session) {
    return (
      <AdminLoginPage
        initialBanner={banner?.text ?? null}
        onAuthenticated={(resp, remember) => {
          const next: AdminSession = {
            token: resp.accessToken,
            userId: resp.userId,
            email: resp.email,
            displayName: resp.displayName,
            expiresAt: resp.expiresAt,
          };
          if (remember) {
            localStorage.setItem(SESSION_KEY, JSON.stringify(next));
          } else {
            sessionStorage.setItem(SESSION_KEY, JSON.stringify(next));
          }
          setBanner(null);
          setSession(next);
          setTab('overview');
        }}
      />
    );
  }

  return (
    <AdminConsoleShell
      session={session}
      tab={tab}
      onTabChange={setTab}
      banner={banner}
      onClearBanner={() => setBanner(null)}
      onShowBanner={(kind, text) => setBanner({ kind, text })}
      onSignOut={handleSignOut}
    />
  );
}

function AdminLoginPage({
  initialBanner,
  onAuthenticated,
}: {
  initialBanner: string | null;
  onAuthenticated: (resp: AdminLoginResponse, remember: boolean) => void;
}) {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [remember, setRemember] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<{ code: string; message: string } | null>(
    initialBanner ? { code: 'SESSION_EXPIRED', message: initialBanner } : null,
  );
  const [lockSeconds, setLockSeconds] = useState(0);

  useEffect(() => {
    if (lockSeconds <= 0) return;
    const id = window.setInterval(() => {
      setLockSeconds((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 1000);
    return () => window.clearInterval(id);
  }, [lockSeconds]);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (lockSeconds > 0 || submitting) return;
    setError(null);
    setSubmitting(true);
    try {
      const resp = await adminApi.login(email.trim(), password);
      onAuthenticated(resp, remember);
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 429) {
          setLockSeconds(err.retryAfterSeconds ?? 15 * 60);
        } else if (err.status === 401) {
          setPassword('');
        }
        setError({ code: err.code, message: err.message });
      } else {
        setError({ code: 'NETWORK_ERROR', message: 'Unable to reach FinSync backend API.' });
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="login-shell">
      <div className="login-card">
        <div className="brand-row" style={{ marginBottom: 24 }}>
          <div className="brand-badge">
            <Shield size={20} />
          </div>
          <div>
            <div style={{ fontWeight: 700, fontSize: 18 }}>FinSync</div>
            <div style={{ fontSize: 11, color: 'var(--dim)', letterSpacing: '0.1em' }}>ADMIN</div>
          </div>
        </div>

        <div className="eyebrow" style={{ marginBottom: 8 }}>ADMIN CONSOLE</div>
        <h1 style={{ margin: '0 0 6px', fontSize: 28, fontWeight: 700 }}>Welcome back.</h1>
        <p style={{ margin: '0 0 22px', color: 'var(--muted)', fontSize: 14 }}>
          Sign in to manage the FinSync platform.
        </p>

        {error && (
          <div className="alert alert-error" role="alert">
            <strong>
              {error.code === 'INSUFFICIENT_PRIVILEGES'
                ? '403 Forbidden — '
                : error.code === 'RATE_LIMIT_LOCKED'
                  ? 'Rate Limit Active — '
                  : ''}
            </strong>
            {error.message}
            {lockSeconds > 0 && (
              <div style={{ marginTop: 6, fontWeight: 700 }}>
                Console access locked for {formatCountdown(lockSeconds)}
              </div>
            )}
          </div>
        )}

        <form onSubmit={handleSubmit}>
          <div style={{ marginBottom: 16 }}>
            <label className="field-label" htmlFor="admin-email">Email address</label>
            <input
              id="admin-email"
              className="input"
              type="email"
              required
              autoComplete="username"
              placeholder="admin@finsync.app"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>

          <div style={{ marginBottom: 16 }}>
            <label className="field-label" htmlFor="admin-password">Password</label>
            <div style={{ position: 'relative' }}>
              <input
                id="admin-password"
                className="input"
                type={showPassword ? 'text' : 'password'}
                required
                autoComplete="current-password"
                placeholder="Enter your password"
                style={{ paddingRight: 44 }}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
              <button
                type="button"
                aria-label={showPassword ? 'Hide password' : 'Show password'}
                onClick={() => setShowPassword((v) => !v)}
                style={{
                  position: 'absolute',
                  right: 10,
                  top: '50%',
                  transform: 'translateY(-50%)',
                  background: 'none',
                  border: 'none',
                  color: 'var(--emerald)',
                  cursor: 'pointer',
                  fontSize: 12,
                  fontWeight: 600,
                }}
              >
                {showPassword ? <EyeOff size={16} /> : <Eye size={16} />}
              </button>
            </div>
          </div>

          <label
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: 8,
              fontSize: 13,
              color: 'var(--muted)',
              marginBottom: 20,
              cursor: 'pointer',
            }}
          >
            <input
              type="checkbox"
              checked={remember}
              onChange={(e) => setRemember(e.target.checked)}
            />
            Remember me
          </label>

          <button
            className="btn btn-primary"
            style={{ width: '100%' }}
            type="submit"
            disabled={submitting || lockSeconds > 0}
          >
            {submitting
              ? 'Authenticating...'
              : lockSeconds > 0
                ? `Locked (${formatCountdown(lockSeconds)})`
                : 'Login to Console'}
          </button>
        </form>
      </div>
    </div>
  );
}

function AdminConsoleShell({
  session,
  tab,
  onTabChange,
  banner,
  onClearBanner,
  onShowBanner,
  onSignOut,
}: {
  session: AdminSession;
  tab: Tab;
  onTabChange: (t: Tab) => void;
  banner: { kind: 'success' | 'error'; text: string } | null;
  onClearBanner: () => void;
  onShowBanner: (kind: 'success' | 'error', text: string) => void;
  onSignOut: (notice?: string) => void;
}) {
  const [overview, setOverview] = useState<AdminOverviewResponse | null>(null);
  const [runningSweep, setRunningSweep] = useState(false);

  const handleApiError = useCallback(
    (err: unknown) => {
      if (err instanceof ApiError) {
        if (err.status === 401) {
          onSignOut('Your administrative session has expired.');
          return;
        }
        onShowBanner('error', err.message);
      } else {
        onShowBanner('error', 'Network error communicating with FinSync API.');
      }
    },
    [onShowBanner, onSignOut],
  );

  const loadOverview = useCallback(async () => {
    try {
      const data = await adminApi.overview(session.token);
      setOverview(data);
    } catch (err) {
      handleApiError(err);
    }
  }, [session.token, handleApiError]);

  useEffect(() => {
    loadOverview();
  }, [loadOverview]);

  const tabTitle =
    tab === 'overview'
      ? 'Overview'
      : tab === 'users'
        ? 'User Management'
        : tab === 'taxonomies'
          ? 'Taxonomies & Settings'
          : 'Security Audit Logs';

  return (
    <div className="admin-layout">
      <aside className="sidebar">
        <div>
          <div className="brand-row" style={{ padding: '4px 8px' }}>
            <div className="brand-badge">
              <Shield size={18} />
            </div>
            <div>
              <div style={{ fontWeight: 700, fontSize: 16 }}>FinSync</div>
              <div style={{ fontSize: 10, color: 'var(--dim)', letterSpacing: '0.1em' }}>ADMIN</div>
            </div>
          </div>

          <div className="nav-section-title">Workspace</div>
          <nav style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
            <button
              className={`nav-item ${tab === 'overview' ? 'active' : ''}`}
              onClick={() => onTabChange('overview')}
            >
              <LayoutDashboard size={17} /> Overview
            </button>
            <button
              className={`nav-item ${tab === 'users' ? 'active' : ''}`}
              onClick={() => onTabChange('users')}
            >
              <Users size={17} /> User Management
            </button>
            <button
              className={`nav-item ${tab === 'taxonomies' ? 'active' : ''}`}
              onClick={() => onTabChange('taxonomies')}
            >
              <Settings2 size={17} /> Taxonomies & Settings
            </button>
            <button
              className={`nav-item ${tab === 'audit' ? 'active' : ''}`}
              onClick={() => onTabChange('audit')}
            >
              <ShieldAlert size={17} /> Security Audit Logs
            </button>
          </nav>
        </div>

        <div>
          <div className="nav-section-title">Account</div>
          <div
            className="card"
            style={{ padding: 12, marginBottom: 10, display: 'flex', alignItems: 'center', gap: 10 }}
          >
            <div
              style={{
                width: 34,
                height: 34,
                borderRadius: 999,
                background: 'var(--emerald)',
                color: '#032217',
                fontWeight: 700,
                display: 'grid',
                placeItems: 'center',
                fontSize: 12,
                flexShrink: 0,
              }}
            >
              {(session.displayName || session.email).slice(0, 2).toUpperCase()}
            </div>
            <div style={{ minWidth: 0 }}>
              <div
                style={{
                  fontSize: 13,
                  fontWeight: 600,
                  overflow: 'hidden',
                  textOverflow: 'ellipsis',
                  whiteSpace: 'nowrap',
                }}
              >
                {session.displayName || 'Administrator'}
              </div>
              <div style={{ fontSize: 11, color: 'var(--dim)' }}>ROLE_ADMIN</div>
            </div>
          </div>
          <button
            className="nav-item"
            onClick={() => onSignOut()}
            style={{ color: '#fca5a5' }}
          >
            <LogOut size={16} /> Sign Out
          </button>
        </div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <div style={{ fontSize: 13, color: 'var(--muted)' }}>
            Admin Console <span style={{ margin: '0 8px', color: 'var(--dim)' }}>/</span>
            <strong style={{ color: 'var(--text)' }}>{tabTitle}</strong>
          </div>
          <button className="btn btn-ghost" onClick={loadOverview}>
            <RefreshCw size={14} /> Refresh
          </button>
        </header>

        <div className="content-wrap">
          {banner && (
            <div
              className={`alert ${banner.kind === 'error' ? 'alert-error' : 'alert-success'}`}
              style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}
            >
              <span>{banner.text}</span>
              <button
                type="button"
                onClick={onClearBanner}
                style={{ background: 'none', border: 'none', color: 'inherit', cursor: 'pointer' }}
              >
                <X size={16} />
              </button>
            </div>
          )}

          {tab === 'overview' && (
            <OverviewTab
              session={session}
              overview={overview}
              runningSweep={runningSweep}
              onRunSweep={async () => {
                setRunningSweep(true);
                try {
                  const res = await adminApi.triggerBatchSweep(session.token);
                  onShowBanner(
                    'success',
                    `Batch sweep #${res.id} completed (${res.status}): ${res.sentCount} sent, ${res.skippedCount} skipped.`,
                  );
                  await loadOverview();
                } catch (err) {
                  handleApiError(err);
                } finally {
                  setRunningSweep(false);
                }
              }}
            />
          )}

          {tab === 'users' && (
            <UsersTab
              token={session.token}
              currentAdminId={session.userId}
              overview={overview}
              onUserUpdated={loadOverview}
              onNotify={onShowBanner}
              onError={handleApiError}
            />
          )}

          {tab === 'taxonomies' && (
            <TaxonomiesTab
              token={session.token}
              onChanged={loadOverview}
              onNotify={onShowBanner}
              onError={handleApiError}
            />
          )}

          {tab === 'audit' && <AuditLogsTab token={session.token} onError={handleApiError} />}
        </div>
      </main>
    </div>
  );
}

function OverviewTab({
  session,
  overview,
  runningSweep,
  onRunSweep,
}: {
  session: AdminSession;
  overview: AdminOverviewResponse | null;
  runningSweep: boolean;
  onRunSweep: () => void;
}) {
  return (
    <div>
      <div className="eyebrow">PLATFORM TELEMETRY</div>
      <h1 style={{ margin: '6px 0 4px', fontSize: 28 }}>
        Welcome, {session.displayName || 'Administrator'}
      </h1>
      <p style={{ margin: 0, color: 'var(--muted)', fontSize: 14 }}>
        Aggregate system status without exposing private user transaction notes.
      </p>

      <div className="kpi-grid">
        <KpiCard
          icon={<Users size={20} color="#10b981" />}
          iconBg="var(--emerald-tint)"
          label="Total Users"
          value={overview ? overview.totalUsers.toLocaleString() : '—'}
          hint={overview ? `${overview.activeUsers} active · ${overview.lockedUsers} locked` : ''}
        />
        <KpiCard
          icon={<Activity size={20} color="#38bdf8" />}
          iconBg="rgba(56,189,248,0.14)"
          label="Shared Groups"
          value={overview ? overview.totalSharedGroups.toLocaleString() : '—'}
          hint="Collaborative ledgers"
        />
        <KpiCard
          icon={<CheckCircle2 size={20} color="#8b5cf6" />}
          iconBg="var(--violet-tint)"
          label="Transactions Recorded"
          value={overview ? overview.totalTransactions.toLocaleString() : '—'}
          hint="Metadata aggregate count only"
        />
        <KpiCard
          icon={<Shield size={20} color="#10b981" />}
          iconBg="var(--emerald-tint)"
          label="System Health"
          value={overview?.systemHealth || 'OPERATIONAL'}
          hint={overview ? `1 USD = ${overview.usdToVndRate.toLocaleString()} VND` : ''}
        />
      </div>

      <div className="card">
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            gap: 12,
            flexWrap: 'wrap',
            marginBottom: 16,
          }}
        >
          <div>
            <h2 style={{ margin: '0 0 4px', fontSize: 18 }}>
              UC-DL-14 Budget Alerts & Debt Reminder Batches
            </h2>
            <p style={{ margin: 0, color: 'var(--muted)', fontSize: 13 }}>
              Evaluate active 80%/100% budgets and outstanding group debts safely with deduplication.
            </p>
          </div>
          <button className="btn btn-primary" disabled={runningSweep} onClick={onRunSweep}>
            <RefreshCw size={15} /> {runningSweep ? 'Running Sweep...' : 'Run Batch Sweep Now'}
          </button>
        </div>

        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Run ID</th>
                <th>Status</th>
                <th>Eligible</th>
                <th>Sent</th>
                <th>Skipped</th>
                <th>Failed</th>
                <th>Trigger</th>
                <th>Started</th>
              </tr>
            </thead>
            <tbody>
              {(overview?.recentBatchRuns || []).length === 0 ? (
                <tr>
                  <td colSpan={8} style={{ color: 'var(--muted)', textAlign: 'center' }}>
                    No batch runs recorded yet. Click "Run Batch Sweep Now" to execute a sweep.
                  </td>
                </tr>
              ) : (
                overview!.recentBatchRuns.map((run) => (
                  <tr key={run.id}>
                    <td>#{run.id}</td>
                    <td>
                      <span
                        className={`badge ${
                          run.status === 'SUCCEEDED'
                            ? 'badge-active'
                            : run.status === 'FAILED'
                              ? 'badge-locked'
                              : 'badge-neutral'
                        }`}
                      >
                        {run.status}
                      </span>
                    </td>
                    <td>{run.eligibleCount}</td>
                    <td>{run.sentCount}</td>
                    <td>{run.skippedCount}</td>
                    <td>{run.failedCount}</td>
                    <td>{run.triggeredBy}</td>
                    <td>{formatDateTime(run.startedAt)}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}

function UsersTab({
  token,
  currentAdminId,
  overview,
  onUserUpdated,
  onNotify,
  onError,
}: {
  token: string;
  currentAdminId: string;
  overview: AdminOverviewResponse | null;
  onUserUpdated: () => void;
  onNotify: (kind: 'success' | 'error', text: string) => void;
  onError: (err: unknown) => void;
}) {
  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [page, setPage] = useState(0);
  const [usersPage, setUsersPage] = useState<AdminUserSummary[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(false);

  const [selectedDetail, setSelectedDetail] = useState<AdminUserDetailResponse | null>(null);
  const [lockTarget, setLockTarget] = useState<AdminUserSummary | null>(null);
  const [lockReason, setLockReason] = useState('');
  const [lockError, setLockError] = useState<string | null>(null);
  const [unlockTarget, setUnlockTarget] = useState<AdminUserSummary | null>(null);
  const [submittingAction, setSubmittingAction] = useState(false);

  useEffect(() => {
    const id = window.setTimeout(() => {
      setDebouncedQuery(query);
      setPage(0);
    }, 300);
    return () => window.clearTimeout(id);
  }, [query]);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    try {
      const resp = await adminApi.listUsers(token, {
        query: debouncedQuery.trim() || undefined,
        status: statusFilter,
        page,
        size: 20,
      });
      setUsersPage(resp.content);
      setTotalElements(resp.totalElements);
      setTotalPages(resp.totalPages);
    } catch (err) {
      onError(err);
    } finally {
      setLoading(false);
    }
  }, [token, debouncedQuery, statusFilter, page, onError]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  function exportCsv() {
    const header = ['USER ID', 'NAME', 'EMAIL', 'ROLE', 'STATUS', 'WALLETS', 'GROUPS', 'CREATED AT'];
    const rows = usersPage.map((u) => [
      u.userCode,
      u.displayName || '',
      u.email,
      u.role,
      u.status,
      String(u.walletCount),
      String(u.groupCount),
      u.createdAt,
    ]);
    const csv = [header, ...rows]
      .map((cols) => cols.map((c) => `"${c.replace(/"/g, '""')}"`).join(','))
      .join('\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = 'finsync-users.csv';
    link.click();
    URL.revokeObjectURL(url);
  }

  return (
    <div>
      <div className="eyebrow">USER GOVERNANCE</div>
      <h1 style={{ margin: '6px 0 4px', fontSize: 26 }}>User Management</h1>
      <p style={{ margin: '0 0 18px', color: 'var(--muted)', fontSize: 14 }}>
        Search registered accounts, inspect non-private telemetry, and lock/unlock access with audit reasons.
      </p>

      {overview && (
        <div className="kpi-grid">
          <KpiCard
            icon={<Users size={18} color="#10b981" />}
            iconBg="var(--emerald-tint)"
            label="Total Users"
            value={overview.totalUsers.toLocaleString()}
          />
          <KpiCard
            icon={<CheckCircle2 size={18} color="#10b981" />}
            iconBg="var(--emerald-tint)"
            label="Active Users"
            value={overview.activeUsers.toLocaleString()}
          />
          <KpiCard
            icon={<Lock size={18} color="#ef4444" />}
            iconBg="var(--danger-tint)"
            label="Locked Accounts"
            value={overview.lockedUsers.toLocaleString()}
          />
        </div>
      )}

      <div className="card">
        <div
          style={{
            display: 'flex',
            gap: 12,
            flexWrap: 'wrap',
            alignItems: 'center',
            justifyContent: 'space-between',
            marginBottom: 16,
          }}
        >
          <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', flex: 1 }}>
            <div style={{ position: 'relative', minWidth: 260, flex: 1, maxWidth: 380 }}>
              <Search
                size={15}
                style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)', color: 'var(--dim)' }}
              />
              <input
                className="input"
                style={{ paddingLeft: 36 }}
                placeholder="Search name or email..."
                value={query}
                onChange={(e) => setQuery(e.target.value)}
              />
            </div>
            <select
              className="input"
              style={{ width: 170 }}
              value={statusFilter}
              onChange={(e) => {
                setStatusFilter(e.target.value);
                setPage(0);
              }}
            >
              <option value="ALL">All statuses</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="LOCKED">LOCKED</option>
            </select>
          </div>
          <button className="btn btn-ghost" onClick={exportCsv} disabled={usersPage.length === 0}>
            <Download size={15} /> Export CSV
          </button>
        </div>

        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>User ID</th>
                <th>User</th>
                <th>Email</th>
                <th>Registration Date</th>
                <th>Wallets</th>
                <th>Status</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={7} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    Loading user directory...
                  </td>
                </tr>
              ) : usersPage.length === 0 ? (
                <tr>
                  <td colSpan={7} style={{ textAlign: 'center', padding: 36 }}>
                    <div style={{ color: 'var(--muted)', marginBottom: 12 }}>
                      No registered accounts found matching your query.
                    </div>
                    <button
                      className="btn btn-ghost"
                      onClick={() => {
                        setQuery('');
                        setDebouncedQuery('');
                        setStatusFilter('ALL');
                      }}
                    >
                      Clear Filters
                    </button>
                  </td>
                </tr>
              ) : (
                usersPage.map((user) => {
                  const isSelf = user.id === currentAdminId;
                  return (
                    <tr
                      key={user.id}
                      className="clickable"
                      onClick={async () => {
                        try {
                          const detail = await adminApi.userDetail(token, user.id);
                          setSelectedDetail(detail);
                        } catch (err) {
                          onError(err);
                        }
                      }}
                    >
                      <td style={{ fontFamily: 'monospace', color: 'var(--muted)' }}>{user.userCode}</td>
                      <td>
                        <strong>{user.displayName || 'Unnamed User'}</strong>
                        <div style={{ fontSize: 11, color: 'var(--dim)' }}>{user.role}</div>
                      </td>
                      <td>{user.email}</td>
                      <td>{formatDate(user.createdAt)}</td>
                      <td>{user.walletCount}</td>
                      <td>
                        <span className={`badge ${user.status === 'ACTIVE' ? 'badge-active' : 'badge-locked'}`}>
                          {user.status}
                        </span>
                      </td>
                      <td onClick={(e) => e.stopPropagation()}>
                        {user.status === 'ACTIVE' ? (
                          <button
                            className="btn btn-outline-danger"
                            disabled={isSelf}
                            title={isSelf ? 'Administrators cannot lock their own account.' : 'Lock Account'}
                            onClick={() => {
                              setLockTarget(user);
                              setLockReason('');
                              setLockError(null);
                            }}
                          >
                            <Lock size={14} /> Lock Account
                          </button>
                        ) : (
                          <button
                            className="btn btn-outline-emerald"
                            onClick={() => setUnlockTarget(user)}
                          >
                            <Unlock size={14} /> Unlock Account
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            marginTop: 14,
            fontSize: 13,
            color: 'var(--muted)',
          }}
        >
          <span>{totalElements} users total</span>
          <div style={{ display: 'flex', gap: 8 }}>
            <button className="btn btn-ghost" disabled={page <= 0} onClick={() => setPage((p) => p - 1)}>
              Previous
            </button>
            <button
              className="btn btn-ghost"
              disabled={page + 1 >= totalPages}
              onClick={() => setPage((p) => p + 1)}
            >
              Next
            </button>
          </div>
        </div>
      </div>

      {/* UC-ADM-02 User Telemetry Slide-out Drawer */}
      {selectedDetail && (
        <div className="drawer-backdrop" onClick={() => setSelectedDetail(null)}>
          <div className="drawer-panel" onClick={(e) => e.stopPropagation()}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <div>
                <div className="eyebrow">LIVE USER TELEMETRY</div>
                <h2 style={{ margin: '4px 0 0', fontSize: 20 }}>
                  {selectedDetail.user.displayName || selectedDetail.user.email}
                </h2>
                <div style={{ fontSize: 12, color: 'var(--muted)' }}>
                  {selectedDetail.user.userCode} · {selectedDetail.user.email}
                </div>
              </div>
              <button className="btn btn-ghost" onClick={() => setSelectedDetail(null)}>
                <X size={16} />
              </button>
            </div>

            <div className="card" style={{ padding: 14 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span>Account status</span>
                <span
                  className={`badge ${selectedDetail.user.status === 'ACTIVE' ? 'badge-active' : 'badge-locked'}`}
                >
                  {selectedDetail.user.status}
                </span>
              </div>
              {selectedDetail.user.lockReason && (
                <div style={{ marginTop: 8, fontSize: 12, color: '#fca5a5' }}>
                  Lock reason: {selectedDetail.user.lockReason}
                </div>
              )}
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
              <div className="card" style={{ padding: 12 }}>
                <div style={{ fontSize: 11, color: 'var(--dim)' }}>Active Wallets</div>
                <div style={{ fontSize: 18, fontWeight: 700 }}>{selectedDetail.user.walletCount}</div>
              </div>
              <div className="card" style={{ padding: 12 }}>
                <div style={{ fontSize: 11, color: 'var(--dim)' }}>Shared Groups</div>
                <div style={{ fontSize: 18, fontWeight: 700 }}>{selectedDetail.user.groupCount}</div>
              </div>
              <div className="card" style={{ padding: 12 }}>
                <div style={{ fontSize: 11, color: 'var(--dim)' }}>Tx Metadata Count</div>
                <div style={{ fontSize: 18, fontWeight: 700 }}>{selectedDetail.user.transactionCount}</div>
              </div>
              <div className="card" style={{ padding: 12 }}>
                <div style={{ fontSize: 11, color: 'var(--dim)' }}>Last Login</div>
                <div style={{ fontSize: 13, fontWeight: 600 }}>
                  {formatDateTime(selectedDetail.user.lastLoginAt)}
                </div>
              </div>
            </div>

            <div>
              <div className="eyebrow" style={{ marginBottom: 8 }}>RECENT AUDIT EVENTS</div>
              {selectedDetail.recentAuditEvents.length === 0 ? (
                <div style={{ color: 'var(--muted)', fontSize: 13 }}>No recent governance events.</div>
              ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                  {selectedDetail.recentAuditEvents.map((ev) => (
                    <div key={ev.id} className="card" style={{ padding: 12 }}>
                      <div style={{ fontWeight: 600, fontSize: 13 }}>{ev.action}</div>
                      {ev.reason && <div style={{ fontSize: 12, color: 'var(--muted)' }}>{ev.reason}</div>}
                      <div style={{ fontSize: 11, color: 'var(--dim)', marginTop: 4 }}>
                        {formatDateTime(ev.createdAt)}
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* UC-ADM-03 Lock Modal */}
      {lockTarget && (
        <div className="modal-backdrop" onClick={() => setLockTarget(null)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <h2 style={{ margin: '0 0 6px' }}>Lock User Account</h2>
            <p style={{ margin: '0 0 14px', color: 'var(--muted)', fontSize: 13 }}>
              {lockTarget.displayName || lockTarget.email} ({lockTarget.userCode})
            </p>
            <div className="alert alert-warning">
              Locking this account immediately revokes active tokens and prevents signing in.
            </div>
            <label className="field-label" htmlFor="lock-reason">
              Reason for Administrative Lock (min 10 characters)
            </label>
            <textarea
              id="lock-reason"
              className="input"
              rows={3}
              placeholder="Reported by multiple members for debt settlement evasion..."
              value={lockReason}
              onChange={(e) => {
                setLockReason(e.target.value);
                setLockError(null);
              }}
            />
            {lockError && <div className="alert alert-error" style={{ marginTop: 10 }}>{lockError}</div>}
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10, marginTop: 18 }}>
              <button className="btn btn-ghost" onClick={() => setLockTarget(null)}>
                Cancel
              </button>
              <button
                className="btn btn-danger"
                disabled={submittingAction}
                onClick={async () => {
                  if (lockReason.trim().length < 10) {
                    setLockError('A detailed audit reason of at least 10 characters is mandatory.');
                    return;
                  }
                  setSubmittingAction(true);
                  try {
                    await adminApi.updateUserStatus(token, lockTarget.id, 'LOCKED', lockReason.trim());
                    setLockTarget(null);
                    onNotify('success', 'Account locked successfully.');
                    await loadUsers();
                    onUserUpdated();
                  } catch (err) {
                    if (err instanceof ApiError) setLockError(err.message);
                    else onError(err);
                  } finally {
                    setSubmittingAction(false);
                  }
                }}
              >
                {submittingAction ? 'Locking...' : 'Confirm Lock'}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* UC-ADM-03 Unlock Modal */}
      {unlockTarget && (
        <div className="modal-backdrop" onClick={() => setUnlockTarget(null)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <h2 style={{ margin: '0 0 6px' }}>Unlock User Account</h2>
            <p style={{ margin: '0 0 18px', color: 'var(--muted)', fontSize: 13 }}>
              Restore active access for <strong>{unlockTarget.email}</strong>?
            </p>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
              <button className="btn btn-ghost" onClick={() => setUnlockTarget(null)}>
                Cancel
              </button>
              <button
                className="btn btn-primary"
                disabled={submittingAction}
                onClick={async () => {
                  setSubmittingAction(true);
                  try {
                    await adminApi.updateUserStatus(
                      token,
                      unlockTarget.id,
                      'ACTIVE',
                      'Account unlocked by administrator',
                    );
                    setUnlockTarget(null);
                    onNotify('success', 'Account restored to active status.');
                    await loadUsers();
                    onUserUpdated();
                  } catch (err) {
                    onError(err);
                  } finally {
                    setSubmittingAction(false);
                  }
                }}
              >
                {submittingAction ? 'Unlocking...' : 'Confirm Unlock'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function TaxonomiesTab({
  token,
  onChanged,
  onNotify,
  onError,
}: {
  token: string;
  onChanged: () => void;
  onNotify: (kind: 'success' | 'error', text: string) => void;
  onError: (err: unknown) => void;
}) {
  const [data, setData] = useState<AdminTaxonomiesResponse | null>(null);
  const [showAdd, setShowAdd] = useState(false);
  const [catName, setCatName] = useState('');
  const [catType, setCatType] = useState<'EXPENSE' | 'INCOME'>('EXPENSE');
  const [catColor, setCatColor] = useState('amber');
  const [catError, setCatError] = useState<string | null>(null);
  const [savingCat, setSavingCat] = useState(false);

  const [showRate, setShowRate] = useState(false);
  const [rateInput, setRateInput] = useState('');
  const [savingRate, setSavingRate] = useState(false);
  const [archivePrompt, setArchivePrompt] = useState<{ cat: AdminCategoryItem; message: string } | null>(
    null,
  );

  const load = useCallback(async () => {
    try {
      const resp = await adminApi.taxonomies(token);
      setData(resp);
      setRateInput(String(resp.currentRate.rate));
    } catch (err) {
      onError(err);
    }
  }, [token, onError]);

  useEffect(() => {
    load();
  }, [load]);

  return (
    <div>
      <div className="eyebrow">SYSTEM CONFIGURATION</div>
      <div
        style={{
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          gap: 12,
          flexWrap: 'wrap',
          marginBottom: 20,
        }}
      >
        <div>
          <h1 style={{ margin: '6px 0 4px', fontSize: 26 }}>
            Global System Taxonomies & Currency Settings
          </h1>
          <p style={{ margin: 0, color: 'var(--muted)', fontSize: 14 }}>
            Manage default categories and USD/VND reference exchange rates across FinSync.
          </p>
        </div>
        <button
          className="btn btn-primary"
          onClick={() => {
            setCatName('');
            setCatType('EXPENSE');
            setCatError(null);
            setShowAdd(true);
          }}
        >
          <Plus size={16} /> Add Default Category
        </button>
      </div>

      <div className="kpi-grid" style={{ marginTop: 0 }}>
        <div className="card">
          <div style={{ fontSize: 12, color: 'var(--dim)' }}>Base Currency</div>
          <div style={{ fontSize: 20, fontWeight: 700, marginTop: 4 }}>
            {data?.baseCurrency || 'VND'} — Vietnamese Dong
          </div>
          <div style={{ fontSize: 12, color: 'var(--muted)', marginTop: 4 }}>
            Default reporting base
          </div>
        </div>
        <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <div>
            <div style={{ fontSize: 12, color: 'var(--dim)' }}>Reference Exchange Rate</div>
            <div style={{ fontSize: 20, fontWeight: 700, marginTop: 4 }}>
              1 USD = {data ? data.currentRate.rate.toLocaleString() : '25,450'} VND
            </div>
            <div style={{ fontSize: 12, color: 'var(--muted)', marginTop: 4 }}>
              Updated {formatDateTime(data?.currentRate.createdAt || null)}
            </div>
          </div>
          <button className="btn btn-outline-emerald" onClick={() => setShowRate(true)}>
            Edit Rate
          </button>
        </div>
      </div>

      <h2 style={{ fontSize: 18, margin: '8px 0 12px' }}>Default Transaction Categories</h2>
      <div className="cat-grid">
        {(data?.categories || []).map((cat) => (
          <div key={cat.id} className="card" style={{ opacity: cat.archived ? 0.65 : 1 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <span
                style={{
                  width: 32,
                  height: 32,
                  borderRadius: 10,
                  background: `${colorHex(cat.colorKey)}26`,
                  border: `1px solid ${colorHex(cat.colorKey)}`,
                  display: 'inline-block',
                }}
              />
              <span className={`badge ${cat.archived ? 'badge-locked' : 'badge-neutral'}`}>
                {cat.archived ? 'ARCHIVED' : cat.type}
              </span>
            </div>
            <div style={{ fontSize: 16, fontWeight: 700, marginTop: 12 }}>{cat.name}</div>
            <div style={{ fontSize: 12, color: 'var(--muted)', marginTop: 4 }}>
              {cat.usageCount} references
            </div>
            <div style={{ display: 'flex', gap: 8, marginTop: 14 }}>
              {cat.archived ? (
                <button
                  className="btn btn-outline-emerald"
                  style={{ padding: '6px 12px', fontSize: 12 }}
                  onClick={async () => {
                    try {
                      await adminApi.restoreCategory(token, cat.id);
                      onNotify('success', `Restored category "${cat.name}".`);
                      await load();
                    } catch (err) {
                      onError(err);
                    }
                  }}
                >
                  Restore
                </button>
              ) : (
                <button
                  className="btn btn-outline-danger"
                  style={{ padding: '6px 12px', fontSize: 12 }}
                  onClick={async () => {
                    try {
                      await adminApi.deleteCategory(token, cat.id);
                      onNotify('success', `Archived category "${cat.name}".`);
                      await load();
                    } catch (err) {
                      if (err instanceof ApiError && err.code === 'CATEGORY_IN_USE') {
                        setArchivePrompt({ cat, message: err.message });
                      } else {
                        onError(err);
                      }
                    }
                  }}
                >
                  <Archive size={13} /> Delete / Archive
                </button>
              )}
            </div>
          </div>
        ))}
      </div>

      {/* Add Category Modal */}
      {showAdd && (
        <div className="modal-backdrop" onClick={() => setShowAdd(false)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <h2 style={{ margin: '0 0 6px' }}>Add Default Category</h2>
            <p style={{ margin: '0 0 16px', color: 'var(--muted)', fontSize: 13 }}>
              Create a category available to every FinSync user.
            </p>
            <label className="field-label" htmlFor="cat-name">Category Name</label>
            <input
              id="cat-name"
              className="input"
              placeholder="Electricity"
              value={catName}
              onChange={(e) => {
                setCatName(e.target.value);
                setCatError(null);
              }}
            />
            <div style={{ marginTop: 14 }}>
              <span className="field-label">Category Type</span>
              <div style={{ display: 'flex', gap: 8 }}>
                {(['EXPENSE', 'INCOME'] as const).map((t) => (
                  <button
                    key={t}
                    type="button"
                    className={`btn ${catType === t ? 'btn-outline-emerald' : 'btn-ghost'}`}
                    style={{ flex: 1 }}
                    onClick={() => setCatType(t)}
                  >
                    {t}
                  </button>
                ))}
              </div>
            </div>
            <div style={{ marginTop: 14 }}>
              <span className="field-label">Choose Color</span>
              <div style={{ display: 'flex', gap: 10 }}>
                {COLOR_SWATCHES.map((s) => (
                  <button
                    key={s.key}
                    type="button"
                    aria-label={s.key}
                    onClick={() => setCatColor(s.key)}
                    style={{
                      width: 28,
                      height: 28,
                      borderRadius: 999,
                      background: s.hex,
                      border: catColor === s.key ? '3px solid #fff' : '2px solid transparent',
                      cursor: 'pointer',
                    }}
                  />
                ))}
              </div>
            </div>
            {catError && <div className="alert alert-error" style={{ marginTop: 14 }}>{catError}</div>}
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10, marginTop: 20 }}>
              <button className="btn btn-ghost" onClick={() => setShowAdd(false)}>Cancel</button>
              <button
                className="btn btn-primary"
                disabled={savingCat}
                onClick={async () => {
                  if (!catName.trim()) {
                    setCatError('Category name is required.');
                    return;
                  }
                  setSavingCat(true);
                  try {
                    await adminApi.createCategory(token, {
                      name: catName.trim(),
                      type: catType,
                      iconKey: 'category',
                      colorKey: catColor,
                    });
                    setShowAdd(false);
                    onNotify('success', 'Category added to default taxonomy.');
                    await load();
                  } catch (err) {
                    if (err instanceof ApiError) setCatError(err.message);
                    else onError(err);
                  } finally {
                    setSavingCat(false);
                  }
                }}
              >
                {savingCat ? 'Saving...' : 'Save Category'}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Archive In-Use Warning Modal */}
      {archivePrompt && (
        <div className="modal-backdrop" onClick={() => setArchivePrompt(null)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 10, color: '#fde68a', marginBottom: 8 }}>
              <AlertTriangle size={20} />
              <h2 style={{ margin: 0 }}>Category In Use</h2>
            </div>
            <p style={{ color: 'var(--muted)', fontSize: 14, lineHeight: 1.5 }}>
              {archivePrompt.message}
            </p>
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10, marginTop: 18 }}>
              <button className="btn btn-ghost" onClick={() => setArchivePrompt(null)}>Cancel</button>
              <button
                className="btn btn-primary"
                onClick={async () => {
                  try {
                    await adminApi.archiveCategory(token, archivePrompt.cat.id);
                    onNotify('success', `Category "${archivePrompt.cat.name}" marked ARCHIVED.`);
                    setArchivePrompt(null);
                    await load();
                  } catch (err) {
                    onError(err);
                  }
                }}
              >
                Archive Instead
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Update Rate Modal */}
      {showRate && (
        <div className="modal-backdrop" onClick={() => setShowRate(false)}>
          <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
            <h2 style={{ margin: '0 0 6px' }}>Update USD / VND Reference Rate</h2>
            <p style={{ margin: '0 0 14px', color: 'var(--muted)', fontSize: 13 }}>
              New conversions use the updated rate; historical ledgers remain immutable.
            </p>
            <label className="field-label" htmlFor="rate-input">VND per 1 USD</label>
            <input
              id="rate-input"
              className="input"
              type="number"
              step="any"
              value={rateInput}
              onChange={(e) => setRateInput(e.target.value)}
            />
            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10, marginTop: 18 }}>
              <button className="btn btn-ghost" onClick={() => setShowRate(false)}>Cancel</button>
              <button
                className="btn btn-primary"
                disabled={savingRate}
                onClick={async () => {
                  const val = Number(rateInput);
                  if (!Number.isFinite(val) || val <= 0) {
                    onNotify('error', 'Exchange rate must be greater than zero.');
                    return;
                  }
                  setSavingRate(true);
                  try {
                    await adminApi.updateExchangeRate(token, val);
                    setShowRate(false);
                    onNotify('success', `Reference rate updated to 1 USD = ${val.toLocaleString()} VND.`);
                    await load();
                    onChanged();
                  } catch (err) {
                    onError(err);
                  } finally {
                    setSavingRate(false);
                  }
                }}
              >
                {savingRate ? 'Updating...' : 'Update Rate'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function AuditLogsTab({ token, onError }: { token: string; onError: (err: unknown) => void }) {
  const [logs, setLogs] = useState<AdminAuditLogItem[]>([]);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  useEffect(() => {
    adminApi
      .auditLogs(token, page, 20)
      .then((res) => {
        setLogs(res.content);
        setTotalPages(res.totalPages);
      })
      .catch(onError);
  }, [token, page, onError]);

  return (
    <div>
      <div className="eyebrow">SECURITY AUDITABILITY</div>
      <h1 style={{ margin: '6px 0 4px', fontSize: 26 }}>Security Audit Logs</h1>
      <p style={{ margin: '0 0 18px', color: 'var(--muted)', fontSize: 14 }}>
        Immutable governance trail for admin logins, account status transitions, and taxonomy updates.
      </p>
      <div className="card">
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Time</th>
                <th>Action</th>
                <th>Actor</th>
                <th>Target</th>
                <th>Reason</th>
                <th>IP</th>
              </tr>
            </thead>
            <tbody>
              {logs.length === 0 ? (
                <tr>
                  <td colSpan={6} style={{ textAlign: 'center', color: 'var(--muted)' }}>
                    No audit records found.
                  </td>
                </tr>
              ) : (
                logs.map((item) => (
                  <tr key={item.id}>
                    <td>{formatDateTime(item.createdAt)}</td>
                    <td><span className="badge badge-neutral">{item.action}</span></td>
                    <td>{item.adminEmail || item.attemptedEmail || '—'}</td>
                    <td>{item.targetUserEmail || item.categoryName || '—'}</td>
                    <td>{item.reason || '—'}</td>
                    <td style={{ fontFamily: 'monospace' }}>{item.remoteIp || '—'}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
        <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8, marginTop: 14 }}>
          <button className="btn btn-ghost" disabled={page <= 0} onClick={() => setPage((p) => p - 1)}>
            Previous
          </button>
          <button
            className="btn btn-ghost"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
          >
            Next
          </button>
        </div>
      </div>
    </div>
  );
}

function KpiCard({
  icon,
  iconBg,
  label,
  value,
  hint,
}: {
  icon: React.ReactNode;
  iconBg: string;
  label: string;
  value: string;
  hint?: string;
}) {
  return (
    <div className="card kpi-card">
      <div className="kpi-icon" style={{ background: iconBg }}>
        {icon}
      </div>
      <div>
        <div style={{ fontSize: 12, color: 'var(--muted)' }}>{label}</div>
        <div style={{ fontSize: 22, fontWeight: 700, marginTop: 2 }}>{value}</div>
        {hint && <div style={{ fontSize: 11, color: 'var(--dim)', marginTop: 2 }}>{hint}</div>}
      </div>
    </div>
  );
}
