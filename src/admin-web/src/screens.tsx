import { useCallback, useEffect, useState, type FormEvent, type ReactNode } from 'react';
import { Dialog, Heading, Icon, errorMessage } from './App';
import type { AdminApi, Category, CategoryFields, CategoryType, Currency, Rate, RateFields, Telemetry, User } from './api';

function useRemote<T>(load: () => Promise<T>) {
  const [revision, setRevision] = useState(0);
  const [state, setState] = useState<{ data?: T; error?: string }>({});
  useEffect(() => {
    let active = true;
    setState({});
    void load().then(data => { if (active) setState({ data }); })
      .catch(failure => { if (active) setState({ error: errorMessage(failure) }); });
    return () => { active = false; };
  }, [load, revision]);
  return { ...state, reload: () => setRevision(value => value + 1) };
}

function Data<T>({ remote, children }: { remote: { data?: T; error?: string; reload: () => void }; children: (data: T) => ReactNode }) {
  if (remote.error) return <div className="panel state"><p role="alert">{remote.error}</p><button onClick={remote.reload}>Retry</button></div>;
  if (remote.data === undefined) return <div className="panel state" role="status">Loading server data…</div>;
  return children(remote.data);
}

function useAction<T>(run: (values: T) => Promise<unknown>, done: () => void) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  return { busy, error, submit: async (values: T) => {
    if (busy) return;
    setBusy(true);
    setError('');
    try { await run(values); done(); }
    catch (failure) { setError(errorMessage(failure)); }
    finally { setBusy(false); }
  } };
}

function FormActions({ label, busy, error, close, danger = false }: {
  label: string; busy: boolean; error: string; close?: () => void; danger?: boolean;
}) {
  return <>{error && <p className="error" role="alert">{error}</p>}
    <div className="actions">
      {close && <button type="button" disabled={busy} onClick={close}>Cancel</button>}
      <button className={danger ? 'danger' : 'primary'} type="submit" disabled={busy}>{busy ? 'Saving…' : label}</button>
    </div>
  </>;
}

export function Overview({ api }: { api: AdminApi }) {
  const [load] = useState(() => () => api.telemetry());
  const remote = useRemote(load);
  const details: [string, [string, keyof Telemetry][]][] = [
    ['Access', [['Active users', 'activeUsers'], ['Locked users', 'lockedUsers'], ['Administrators', 'adminUsers'], ['Active sessions', 'activeSessions']]],
    ['Personal finance', [['Personal wallets', 'totalPersonalWallets'], ['Active transactions', 'activePersonalTransactions'], ['Budgets', 'totalBudgets'], ['Savings goals', 'totalSavingsGoals']]],
    ['Groups', [['Active groups', 'activeGroups'], ['Group expenses', 'totalGroupExpenses'], ['Settlements', 'totalSettlements']]],
    ['Catalog', [['Active categories', 'activeCategories'], ['Archived categories', 'archivedCategories']]],
  ];
  const metrics: [string, keyof Telemetry, string][] = [
    ['Total users', 'totalUsers', 'people'], ['Total groups', 'totalGroups', 'overview'],
    ['Total categories', 'totalCategories', 'layers'],
  ];
  return <>
    <Heading title="Overview" detail="Account access and activity across FinSync."
      action={<button onClick={remote.reload}>Refresh statistics</button>} />
    <Data remote={remote}>{data => <>
      <div className="metric-grid">{metrics.map(([label, key, icon]) => <section className="metric panel" key={key}>
        <span className="metric-icon"><Icon name={icon} /></span><p>{label}</p><strong>{data[key].toLocaleString()}</strong>
      </section>)}</div>
      <div className="detail-grid">{details.map(([title, pairs]) => <section className="panel breakdown" key={title}>
        <h2>{title}</h2><dl>{pairs.map(([label, key]) => <div key={key}><dt>{label}</dt><dd>{data[key].toLocaleString()}</dd></div>)}</dl>
      </section>)}</div>
    </>}</Data>
  </>;
}

export function Users({ api, currentUser }: { api: AdminApi; currentUser: string }) {
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const [criteria, setCriteria] = useState({ query: '', status: '', page: 0 });
  const [target, setTarget] = useState<User | null>(null);
  const [feedback, setFeedback] = useState('');
  const load = useCallback(() => api.users(criteria.query, criteria.status, criteria.page), [api, criteria]);
  const remote = useRemote(load);
  return <>
    <Heading title="Users" detail="Find accounts and manage access to FinSync." />
    <form className="toolbar panel" onSubmit={event => {
      event.preventDefault();
      setCriteria({ query: query.trim(), status, page: 0 });
    }}>
      <label>Search users<input type="search" value={query} onChange={event => setQuery(event.target.value)} placeholder="Name or email" /></label>
      <label>Status<select value={status} onChange={event => setStatus(event.target.value)}>
        <option value="">All statuses</option><option value="ACTIVE">Active</option><option value="LOCKED">Locked</option>
      </select></label>
      <button className="primary">Search</button>
    </form>
    {feedback && <p role="status" className="feedback">{feedback}</p>}
    <Data remote={remote}>{data => <div className="panel">
      <div className="table-wrap"><table>
        <caption className="sr-only">FinSync user accounts</caption>
        <thead><tr><th>Account</th><th>Role</th><th>Status</th><th>Action</th></tr></thead>
        <tbody>{data.content.map(user => <tr key={user.id}>
          <th scope="row"><strong>{user.displayName}</strong><small>{user.email}</small></th>
          <td>{user.role === 'ADMIN' ? 'Admin' : 'User'}</td>
          <td><Badge muted={user.status === 'LOCKED'}>{user.status === 'LOCKED' ? 'Locked' : 'Active'}</Badge></td>
          <td>{user.id === currentUser ? 'Your account' :
            <button onClick={() => setTarget(user)}>{user.status === 'LOCKED' ? 'Unlock' : 'Lock'}</button>}</td>
        </tr>)}</tbody>
      </table></div>
      {data.content.length === 0 && <p className="state">No users match the search.</p>}
      <div className="pagination">
        <span>{data.totalElements} accounts · Page {data.totalPages ? data.page + 1 : 0} of {data.totalPages}</span>
        <div className="actions"><button disabled={criteria.page === 0}
          onClick={() => setCriteria({ ...criteria, page: criteria.page - 1 })}>Previous</button>
          <button disabled={criteria.page + 1 >= data.totalPages}
            onClick={() => setCriteria({ ...criteria, page: criteria.page + 1 })}>Next</button></div>
      </div>
    </div>}</Data>
    {target && <UserDialog user={target} api={api} close={() => setTarget(null)} done={() => {
      setFeedback(target.status === 'LOCKED' ? 'Account unlocked.' : 'Account locked.');
      setTarget(null);
      remote.reload();
    }} />}
  </>;
}

function UserDialog({ user, api, close, done }: { user: User; api: AdminApi; close: () => void; done: () => void }) {
  const lock = user.status !== 'LOCKED';
  const [reason, setReason] = useState('');
  const action = useAction(() => api.changeLock(user.id, lock, reason.trim()), done);
  return <Dialog title={lock ? 'Lock account' : 'Unlock account'} close={close} busy={action.busy}>
    <p>{user.displayName} · {user.email}</p>
    <p>{lock ? 'This revokes active sessions and prevents new sign-ins.' : 'This allows the user to sign in again.'}</p>
    {!lock && user.lockReason && <p>Previous reason: {user.lockReason}</p>}
    <form onSubmit={event => { event.preventDefault(); void action.submit(undefined); }}>
      <label>{lock ? 'Reason for locking' : 'Reason (optional)'}
        <textarea value={reason} onChange={event => setReason(event.target.value)} required={lock} maxLength={500} /></label>
      <FormActions {...action} close={close} label={lock ? 'Confirm lock' : 'Confirm unlock'} danger={lock} />
    </form>
  </Dialog>;
}

export function Categories({ api }: { api: AdminApi }) {
  const [load] = useState(() => () => api.categories());
  const remote = useRemote(load);
  const [filter, setFilter] = useState('ALL');
  const [editor, setEditor] = useState<Category | 'new' | null>(null);
  const [target, setTarget] = useState<Category | null>(null);
  const [feedback, setFeedback] = useState('');
  function done(message: string) { setFeedback(message); setTarget(null); setEditor(null); remote.reload(); }
  return <>
    <Heading title="Categories" detail="Manage the default categories available to FinSync users."
      action={<button className="primary" onClick={() => setEditor('new')}>Create category</button>} />
    <label className="filter">Category status<select value={filter} onChange={event => setFilter(event.target.value)}>
      <option value="ALL">All categories</option><option value="ACTIVE">Active</option><option value="ARCHIVED">Archived</option>
    </select></label>
    {feedback && <p role="status" className="feedback">{feedback}</p>}
    <Data remote={remote}>{data => {
      const shown = data.filter(item => filter === 'ALL' || item.archived === (filter === 'ARCHIVED'));
      return <div className="panel table-wrap"><table>
        <caption className="sr-only">Default categories</caption>
        <thead><tr><th>Name</th><th>Type</th><th>Status</th><th>Actions</th></tr></thead>
        <tbody>{shown.map(item => <tr key={item.id}>
          <th scope="row">{item.name}<small>{item.iconKey} · {item.colorKey}</small></th>
          <td>{item.type === 'EXPENSE' ? 'Expense' : 'Income'}</td>
          <td><Badge muted={item.archived}>{item.archived ? 'Archived' : 'Active'}</Badge></td>
          <td><div className="row-actions"><button onClick={() => setEditor(item)}>Edit</button>
            <button onClick={() => setTarget(item)}>{item.archived ? 'Restore' : 'Archive'}</button></div></td>
        </tr>)}</tbody>
      </table>{shown.length === 0 && <p className="state">No categories match this filter.</p>}</div>;
    }}</Data>
    {editor && <CategoryEditor category={editor === 'new' ? undefined : editor} api={api} close={() => setEditor(null)}
      done={() => done(editor === 'new' ? 'Category created.' : 'Category updated.')} />}
    {target && <ArchiveDialog category={target} api={api} close={() => setTarget(null)}
      done={() => done(target.archived ? 'Category restored.' : 'Category archived.')} />}
  </>;
}

function CategoryEditor({ category, api, close, done }: { category?: Category; api: AdminApi; close: () => void; done: () => void }) {
  const action = useAction((values: CategoryFields & { type: CategoryType }) => {
    const { type, ...fields } = values;
    return category ? api.editCategory(category, fields) : api.createCategory({ ...fields, type });
  }, done);
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    void action.submit({ name: String(form.get('name')).trim(), type: (form.get('type') || category?.type) as CategoryType,
      iconKey: String(form.get('iconKey')).trim(), colorKey: String(form.get('colorKey')).trim() });
  }
  return <Dialog title={category ? 'Edit category' : 'Create category'} close={close} busy={action.busy}>
    <form onSubmit={submit}>
      <label>Name<input name="name" defaultValue={category?.name} required maxLength={100} /></label>
      <label>Type<select name="type" defaultValue={category?.type || 'EXPENSE'} disabled={!!category}>
        <option value="EXPENSE">Expense</option><option value="INCOME">Income</option>
      </select></label>
      <div className="two-fields">
        <label>Icon key<input name="iconKey" defaultValue={category?.iconKey || 'category'} maxLength={50} /></label>
        <label>Color key<input name="colorKey" defaultValue={category?.colorKey || 'slate'} maxLength={30} /></label>
      </div>
      <FormActions {...action} label="Save category" close={close} />
    </form>
  </Dialog>;
}

function ArchiveDialog({ category, api, close, done }: { category: Category; api: AdminApi; close: () => void; done: () => void }) {
  const action = useAction(() => api.archiveCategory(category), done);
  const label = category.archived ? 'Restore category' : 'Archive category';
  return <Dialog title={label} close={close} busy={action.busy}>
    <p>{category.archived ? 'Make' : 'Archive'} <strong>{category.name}</strong>{category.archived ? ' available for new entries.' : '? Existing records stay linked to it.'}</p>
    <form onSubmit={event => { event.preventDefault(); void action.submit(undefined); }}>
      <FormActions {...action} label={category.archived ? 'Confirm restore' : 'Confirm archive'} close={close} />
    </form>
  </Dialog>;
}

export function ExchangeRates({ api }: { api: AdminApi }) {
  const [load] = useState(() => () => api.rates());
  const remote = useRemote(load);
  const [editing, setEditing] = useState<Rate | 'new' | null>(null);
  const [feedback, setFeedback] = useState('');
  return <>
    <Heading title="Exchange rates" detail="Manage rates between VND and USD and review their history."
      action={<button className="primary" onClick={() => setEditing('new')}>Set exchange rate</button>} />
    {feedback && <p role="status" className="feedback">{feedback}</p>}
    <Data remote={remote}>{data => <>
      <h2 className="section-heading">Current rates</h2>
      <RateTable rows={data.currentRates} empty="No exchange rates have been set." edit={setEditing} />
      <h2 className="section-heading">Rate history</h2>
      <RateTable rows={data.history} empty="No rate history yet." />
    </>}</Data>
    {editing && <RateEditor rate={editing === 'new' ? undefined : editing} api={api} close={() => setEditing(null)}
      done={() => { setEditing(null); setFeedback('Exchange rate updated.'); remote.reload(); }} />}
  </>;
}

function RateTable({ rows, empty, edit }: { rows: Rate[]; empty: string; edit?: (row: Rate) => void }) {
  return <div className="panel table-wrap"><table>
    <caption className="sr-only">{edit ? 'Current exchange rates' : 'Exchange rate history'}</caption>
    <thead><tr><th>Currency pair</th><th>Rate</th><th>Effective at</th><th>Source</th>{edit && <th>Action</th>}</tr></thead>
    <tbody>{rows.map(row => <tr key={row.id}>
      <th scope="row">{row.baseCurrency} → {row.targetCurrency}</th><td>{row.rate}</td>
      <td>{new Date(row.effectiveAt).toLocaleString()}</td><td>{row.source}{row.note && <small>{row.note}</small>}</td>
      {edit && <td><button onClick={() => edit(row)}>Edit rate</button></td>}
    </tr>)}</tbody>
  </table>{rows.length === 0 && <p className="state">{empty}</p>}</div>;
}

function RateEditor({ rate, api, close, done }: { rate?: Rate; api: AdminApi; close: () => void; done: () => void }) {
  const [baseCurrency, setBase] = useState<Currency>(rate?.baseCurrency || 'USD');
  const targetCurrency = baseCurrency === 'USD' ? 'VND' : 'USD';
  const action = useAction((fields: RateFields) => api.saveRate(fields), done);
  function validateRate(input: HTMLInputElement) {
    const value = input.value.trim();
    const valid = /^\d{1,13}(?:\.\d{1,6})?$/.test(value) && /[1-9]/.test(value);
    input.setCustomValidity(valid || value === '' ? '' :
      'Enter a positive rate with up to 13 whole digits and 6 decimal places.');
  }
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const input = event.currentTarget.elements.namedItem('rate') as HTMLInputElement;
    validateRate(input);
    if (!input.reportValidity()) return;
    const form = new FormData(event.currentTarget);
    void action.submit({ baseCurrency, targetCurrency, rate: input.value.trim(),
      source: String(form.get('source')).trim(), note: String(form.get('note')).trim() });
  }
  return <Dialog title="Set exchange rate" close={close} busy={action.busy}>
    <form onSubmit={submit}>
      <label>Currency pair<select value={baseCurrency} onChange={event => setBase(event.target.value as Currency)} disabled={!!rate}>
        <option value="USD">USD → VND</option><option value="VND">VND → USD</option>
      </select></label>
      <p>How many {targetCurrency} equal 1 {baseCurrency}?</p>
      <label>Rate<input name="rate" inputMode="decimal" defaultValue={rate?.rate} required
        onChange={event => validateRate(event.currentTarget)} /></label>
      <label>Source<input name="source" maxLength={100} defaultValue={rate?.source || ''} /></label>
      <label>Note<textarea name="note" maxLength={500} defaultValue={rate?.note || ''} /></label>
      <FormActions {...action} label="Save exchange rate" close={close} />
    </form>
  </Dialog>;
}

function Badge({ muted, children }: { muted: boolean; children: ReactNode }) {
  return <span className={muted ? 'badge muted' : 'badge'}>{children}</span>;
}
