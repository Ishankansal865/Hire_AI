import { useMemo, useState } from 'react';
import { createPortal } from 'react-dom';
import { adminApi } from '../../api/index.js';
import { useAuth } from '../../context/AuthContext.jsx';
import { useUi } from '../../context/UiContext.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { date, humanize, relative } from '../../utils/format.js';
import { Avatar, Badge, Card, Empty, ErrorBox, PageHeader } from '../../components/ui.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';
import Icon from '../../components/Icon.jsx';

const ROLES = ['ADMIN', 'RECRUITER', 'CANDIDATE'];

function Modal({ icon, title, message, children, onClose, onSubmit, busy, submitLabel }) {
  return createPortal(
    <div className="modal-backdrop" onMouseDown={onClose}>
      <form className="modal modal-wide" role="dialog" aria-modal="true" onMouseDown={e => e.stopPropagation()}
        onSubmit={e => { e.preventDefault(); onSubmit(); }}>
        <span className="modal-icon"><Icon name={icon} size={22} /></span>
        <h2>{title}</h2>
        {message && <p className="muted">{message}</p>}
        <div className="stack-sm" style={{ marginTop: 16 }}>{children}</div>
        <div className="modal-actions">
          <button type="button" className="btn" onClick={onClose}>Cancel</button>
          <button type="submit" className="btn btn-primary" disabled={busy}>{busy ? 'Saving…' : submitLabel}</button>
        </div>
      </form>
    </div>,
    document.body,
  );
}

/** Add a user, or edit name, role, company, phone and status. */
function UserModal({ existing, isSelf, onClose, onSaved }) {
  const { toast } = useUi();
  const [f, setF] = useState(existing
    ? { fullName: existing.fullName, role: existing.role, company: existing.company ?? '', phone: existing.phone ?? '', enabled: existing.enabled }
    : { email: '', password: '', fullName: '', role: 'RECRUITER', company: '', phone: '' });
  const [busy, setBusy] = useState(false);
  const set = k => e => setF(x => ({ ...x, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value }));
  const lockedRole = existing && (existing.role === 'CANDIDATE' || isSelf);

  const submit = async () => {
    setBusy(true);
    try {
      const saved = existing ? await adminApi.updateUser(existing.id, f) : await adminApi.createUser(f);
      toast.success(existing ? 'User updated' : 'User created', saved.email);
      onSaved(); onClose();
    } catch (e) {
      toast.error('Could not save', e.message);
    } finally { setBusy(false); }
  };

  return (
    <Modal icon={existing ? 'edit' : 'plus'} title={existing ? `Edit ${existing.fullName}` : 'Add a user'}
      message={existing ? existing.email : 'The person can log in straight away with this e-mail and password.'}
      onClose={onClose} onSubmit={submit} busy={busy} submitLabel={existing ? 'Save changes' : 'Create user'}>
      {!existing && <>
        <label className="field"><span>E-mail</span><input type="email" required value={f.email} onChange={set('email')} autoFocus /></label>
        <label className="field"><span>Temporary password</span><input type="text" required minLength={8} value={f.password} onChange={set('password')} placeholder="At least 8 characters" /></label>
      </>}
      <label className="field"><span>Full name</span><input required value={f.fullName} onChange={set('fullName')} autoFocus={!!existing} /></label>
      <label className="field"><span>Role</span>
        <select value={f.role} onChange={set('role')} disabled={lockedRole}>
          {ROLES.filter(r => !existing || existing.role === 'CANDIDATE' || r !== 'CANDIDATE').map(r => <option key={r} value={r}>{humanize(r)}</option>)}
        </select>
        {lockedRole && <small className="muted">{isSelf ? 'You cannot change your own role.' : 'Candidates keep their role because of their profile and applications.'}</small>}
      </label>
      <div className="form-grid">
        <label className="field"><span>Company</span><input value={f.company} onChange={set('company')} placeholder="Optional" /></label>
        <label className="field"><span>Phone</span><input value={f.phone} onChange={set('phone')} placeholder="Optional" /></label>
      </div>
      {existing && !isSelf && (
        <label className="check inline"><input type="checkbox" checked={f.enabled} onChange={set('enabled')} /> Account is active (can log in)</label>
      )}
    </Modal>
  );
}

function PasswordModal({ user, onClose }) {
  const { toast } = useUi();
  const [pw, setPw] = useState('');
  const [busy, setBusy] = useState(false);
  const submit = async () => {
    setBusy(true);
    try {
      await adminApi.resetPassword(user.id, pw);
      toast.success('Password reset', `Share the new password with ${user.fullName}.`);
      onClose();
    } catch (e) { toast.error('Could not reset', e.message); } finally { setBusy(false); }
  };
  return (
    <Modal icon="key" title={`Reset password for ${user.fullName}`} message="Set a new temporary password and share it with the user."
      onClose={onClose} onSubmit={submit} busy={busy} submitLabel="Reset password">
      <label className="field"><span>New password</span><input type="text" required minLength={8} value={pw} onChange={e => setPw(e.target.value)} placeholder="At least 8 characters" autoFocus /></label>
    </Modal>
  );
}

/** Admin: every account on the platform, with search, filters and actions. */
export default function AdminUsers() {
  const { user: me } = useAuth();
  const { toast, confirm } = useUi();
  const { data, error, loading, reload } = useLoad(() => adminApi.users(), []);
  const [query, setQuery] = useState('');
  const [role, setRole] = useState('ALL');
  const [dialog, setDialog] = useState(null);

  const rows = useMemo(() => (data ?? []).filter(u =>
    (role === 'ALL' || (role === 'DISABLED' ? !u.enabled : u.role === role))
    && `${u.fullName} ${u.email} ${u.company ?? ''}`.toLowerCase().includes(query.trim().toLowerCase())), [data, role, query]);
  const count = r => (data ?? []).filter(u => (r === 'DISABLED' ? !u.enabled : u.role === r)).length;

  const toggle = async u => {
    const disabling = u.enabled;
    if (disabling && !(await confirm({ title: `Disable ${u.fullName}?`, message: 'They are signed out at once and cannot log in until you enable the account again.', confirmLabel: 'Disable', danger: true }))) return;
    try {
      await adminApi.updateUser(u.id, { fullName: u.fullName, role: u.role, company: u.company, phone: u.phone, enabled: !u.enabled });
      toast.success(disabling ? 'Account disabled' : 'Account enabled', u.email);
      reload(true);
    } catch (e) { toast.error('Could not update', e.message); }
  };

  const activity = u => (u.role === 'RECRUITER' ? `${u.activity} job${u.activity === 1 ? '' : 's'}`
    : u.role === 'CANDIDATE' ? `${u.activity} application${u.activity === 1 ? '' : 's'}` : '–');

  return (
    <>
      <PageHeader eyebrow="Administration" title="Users" subtitle="Add accounts, change roles, reset passwords and disable access."
        actions={<button className="btn btn-primary" onClick={() => setDialog({ kind: 'add' })}><Icon name="plus" size={16} />Add user</button>} />
      <ErrorBox error={error} onRetry={reload} />
      <div className="row gap-sm wrap toolbar">
        <div className="seg">
          {[['ALL', 'All', data?.length ?? 0], ['ADMIN', 'Admins', count('ADMIN')], ['RECRUITER', 'Recruiters', count('RECRUITER')],
            ['CANDIDATE', 'Candidates', count('CANDIDATE')], ['DISABLED', 'Disabled', count('DISABLED')]].map(([k, l, n]) => (
            <button key={k} className={`seg-btn ${role === k ? 'active' : ''}`} onClick={() => setRole(k)}>{l} <span className="seg-count">{n}</span></button>
          ))}
        </div>
        <span className="grow" />
        <input className="search admin-search" value={query} onChange={e => setQuery(e.target.value)} placeholder="Search name, e-mail or company" aria-label="Search users" />
      </div>

      {loading && !data ? <SkeletonPage /> : data && (
        !rows.length ? <Empty title="No users match" icon="users">Try another filter or search.</Empty> : (
          <Card className="table-card">
            <div className="table-scroll">
              <table className="table admin-users">
                <thead><tr><th>User</th><th>Role</th><th>Activity</th><th>Last login</th><th>Status</th><th className="num">Actions</th></tr></thead>
                <tbody>
                  {rows.map(u => {
                    const self = u.id === me?.id;
                    return (
                      <tr key={u.id} className={u.enabled ? '' : 'row-disabled'}>
                        <td>
                          <div className="person">
                            <Avatar name={u.fullName} size={34} />
                            <div><strong>{u.fullName}{self && <span className="muted small"> (you)</span>}</strong>
                              <div className="muted small">{u.email}{u.company ? ` · ${u.company}` : ''}</div></div>
                          </div>
                        </td>
                        <td><Badge value={u.role} /></td>
                        <td className="muted">{activity(u)}</td>
                        <td className="muted" title={`Joined ${date(u.createdAt)}`}>{u.lastLoginAt ? relative(u.lastLoginAt) : 'Never'}</td>
                        <td>{u.enabled ? <span className="badge badge-good"><span className="badge-dot" />Active</span> : <span className="badge badge-bad"><span className="badge-dot" />Disabled</span>}</td>
                        <td className="num">
                          <div className="row gap-sm actions-end">
                            <button className="btn btn-sm" onClick={() => setDialog({ kind: 'edit', u })} title="Edit user" aria-label="Edit user"><Icon name="edit" size={14} /></button>
                            <button className="btn btn-sm" onClick={() => setDialog({ kind: 'password', u })} title="Reset password" aria-label="Reset password"><Icon name="key" size={14} /></button>
                            {!self && <button className={`btn btn-sm ${u.enabled ? 'btn-danger' : ''}`} onClick={() => toggle(u)}>{u.enabled ? 'Disable' : 'Enable'}</button>}
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          </Card>
        )
      )}

      {dialog?.kind === 'add' && <UserModal onClose={() => setDialog(null)} onSaved={() => reload(true)} />}
      {dialog?.kind === 'edit' && <UserModal existing={dialog.u} isSelf={dialog.u.id === me?.id} onClose={() => setDialog(null)} onSaved={() => reload(true)} />}
      {dialog?.kind === 'password' && <PasswordModal user={dialog.u} onClose={() => setDialog(null)} />}
    </>
  );
}
