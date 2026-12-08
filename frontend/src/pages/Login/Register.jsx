import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext.jsx';
import { ErrorBox } from '../../components/ui.jsx';
import AuthLayout from './AuthLayout.jsx';
import { useUi } from '../../context/UiContext.jsx';


export default function Register() {
  const { register } = useAuth();
  const { toast } = useUi();
  const navigate = useNavigate();
  const [form, setForm] = useState({ fullName: '', email: '', password: '', role: 'CANDIDATE', company: '', phone: '' });
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = k => e => setForm(f => ({ ...f, [k]: e.target.value }));

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const body = { ...form, company: form.company || null, phone: form.phone || null };
      const user = await register(body);
      toast.success(`Welcome to HireAI, ${user.fullName.split(' ')[0]}!`, user.role === 'RECRUITER' ? 'Create your first job to get the agents working.' : 'Browse jobs and apply in one click.');
      navigate(user.role === 'RECRUITER' ? '/dashboard' : '/jobs', { replace: true });
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthLayout>
      <form className="auth-card" onSubmit={submit}>
        <span className="eyebrow">Get started free</span>
        <h1>Create your account</h1>
        <div className="segmented" role="radiogroup" aria-label="I am a">
          {[['CANDIDATE', "I'm looking for a job"], ['RECRUITER', "I'm hiring"]].map(([v, label]) => (
            <button type="button" key={v} role="radio" aria-checked={form.role === v}
              className={form.role === v ? 'active' : ''} onClick={() => setForm(f => ({ ...f, role: v }))}>
              {label}
            </button>
          ))}
        </div>
        <ErrorBox error={error} />
        <label className="field">
          <span>Full name</span>
          <input required value={form.fullName} onChange={set('fullName')} autoComplete="name" />
        </label>
        <label className="field">
          <span>Email</span>
          <input type="email" required value={form.email} onChange={set('email')} autoComplete="email" />
        </label>
        <label className="field">
          <span>Password <span className="muted">(min 8 characters)</span></span>
          <input type="password" required minLength={8} value={form.password} onChange={set('password')} autoComplete="new-password" />
        </label>
        {form.role === 'RECRUITER' && (
          <label className="field">
            <span>Company</span>
            <input value={form.company} onChange={set('company')} autoComplete="organization" />
          </label>
        )}
        <label className="field">
          <span>Phone <span className="muted">(optional)</span></span>
          <input value={form.phone} onChange={set('phone')} autoComplete="tel" />
        </label>
        <button className="btn btn-primary btn-lg btn-block" disabled={busy}>{busy ? 'Creating account…' : 'Create account'}</button>
        <p className="muted center">Already have an account? <Link to="/login">Log in</Link></p>
      </form>
    </AuthLayout>
  );
}
