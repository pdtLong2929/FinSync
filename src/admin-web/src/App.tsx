import { useEffect, useRef, useState, type FormEvent, type ReactNode } from 'react';
import { AdminApi, ApiError, type Profile } from './api';
import { Categories, ExchangeRates, Overview, Users } from './screens';

const tabs = [
  { id: 'overview', label: 'Overview', icon: 'overview' },
  { id: 'users', label: 'Users', icon: 'people' },
  { id: 'categories', label: 'Categories', icon: 'layers' },
  { id: 'rates', label: 'Exchange rates', icon: 'swap' },
] as const;
type Tab = typeof tabs[number]['id'];

export function App() {
  const [profile, setProfile] = useState<Profile | null>(null);
  const [tab, setTab] = useState<Tab>('overview');
  const [sessionNote, setSessionNote] = useState('');
  const [signingOut, setSigningOut] = useState(false);
  const [api] = useState(() => new AdminApi(() => {
    setProfile(null);
    setSessionNote('Your session ended. Sign in again.');
  }));
  const active = tabs.find((item) => item.id === tab)!;

  async function signOut() {
    setSigningOut(true);
    try {
      await api.signOut();
      setSessionNote('');
    } catch {
      setSessionNote('Signed out on this device. The server could not confirm session revocation.');
    } finally {
      setSigningOut(false);
      setProfile(null);
    }
  }

  if (!profile) return <Login notice={sessionNote} onSignIn={async (email, password) => {
    setProfile(await api.signIn(email, password));
    setTab('overview');
    setSessionNote('');
  }} />;

  return <div className="workspace">
    <a className="skip-link" href="#content">Skip to content</a>
    <aside className="sidebar">
      <Brand />
      <nav aria-label="Administration">
        {tabs.map((item) => <button key={item.id} aria-current={tab === item.id ? 'page' : undefined}
          onClick={() => setTab(item.id)}><Icon name={item.icon} />{item.label}</button>)}
      </nav>
      <div className="sidebar-account">
        <span className="avatar" aria-hidden="true">{profile.displayName.slice(0, 1).toUpperCase()}</span>
        <div><strong>{profile.displayName}</strong><small>Administrator</small></div>
        <button className="logout" aria-label="Sign out" title="Sign out" onClick={() => void signOut()} disabled={signingOut}>
          <Icon name="exit" />
        </button>
      </div>
    </aside>
    <main className="main" id="content">
      <header className="topbar"><span>Workspace</span><span aria-hidden="true">/</span><strong>{active.label}</strong></header>
      <div className="content">
        {tab === 'overview' && <Overview api={api} />}
        {tab === 'users' && <Users api={api} currentUser={profile.id} />}
        {tab === 'categories' && <Categories api={api} />}
        {tab === 'rates' && <ExchangeRates api={api} />}
      </div>
    </main>
  </div>;
}

function Brand() {
  return <div className="brand"><div className="brand-mark" aria-hidden="true">F</div>
    <div><strong>FinSync</strong><small>Administration</small></div>
  </div>;
}

function Login({ onSignIn, notice }: { onSignIn: (email: string, password: string) => Promise<void>; notice: string }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    const form = event.currentTarget;
    const data = new FormData(form);
    setBusy(true);
    setError('');
    try {
      await onSignIn(String(data.get('email')), String(data.get('password')));
    } catch (failure) {
      setError(errorMessage(failure));
      (form.elements.namedItem('password') as HTMLInputElement).value = '';
    } finally { setBusy(false); }
  }
  return <main className="login">
    <div className="login-side"><Brand /><p>Manage accounts, categories and exchange rates in one place.</p></div>
    <div className="login-content"><form onSubmit={(event) => void submit(event)}>
      <h1>Administrator sign in</h1>
      <p>Use your FinSync administrator account.</p>
      {notice && <p role="status" className="feedback">{notice}</p>}
      <label>Email<input type="email" name="email" required autoComplete="username" /></label>
      <label>Password<input type="password" name="password" required autoComplete="current-password" /></label>
      {error && <p className="error" role="alert">{error}</p>}
      <button className="primary" type="submit" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
    </form></div>
  </main>;
}

export function errorMessage(failure: unknown) {
  if (failure instanceof ApiError) return failure.message;
  return 'Could not reach FinSync. Check your connection and try again.';
}

export function Heading({ title, detail, action }: { title: string; detail: string; action?: ReactNode }) {
  return <header className="page-heading"><div><h1>{title}</h1><p>{detail}</p></div>{action && <div>{action}</div>}</header>;
}

export function Dialog({ title, children, close, busy }: { title: string; children: ReactNode; close: () => void; busy: boolean }) {
  const node = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = node.current!;
    dialog.showModal();
    return () => dialog.close();
  }, []);
  return <dialog ref={node} aria-label={title} onCancel={(event) => {
    event.preventDefault();
    if (!busy) close();
  }}>
    <h2>{title}</h2>{children}
  </dialog>;
}

export function Icon({ name }: { name: string }) {
  const paths: Record<string, string> = {
    overview: 'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z',
    people: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8 M22 21v-2a4 4 0 0 0-3-4 M16 3a4 4 0 0 1 0 8',
    layers: 'm12 2 9 5-9 5-9-5 9-5z M3 12l9 5 9-5 M3 17l9 5 9-5',
    swap: 'M3 7h17l-4-4 M21 17H4l4 4',
    exit: 'M10 17l5-5-5-5 M15 12H3 M13 3h6a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-6',
  };
  return <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7"
    strokeLinecap="round" strokeLinejoin="round"><path d={paths[name]} /></svg>;
}
