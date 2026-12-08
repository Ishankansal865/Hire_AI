import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { isAdmin, isRecruiter, useAuth } from '../../context/AuthContext.jsx';
import { ErrorBox } from '../../components/ui.jsx';
import AuthLayout from './AuthLayout.jsx';
import { useUi } from '../../context/UiContext.jsx';


export default function Login() {
  const { login } = useAuth();
  const { toast } = useUi();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const user = await login(email, password);
      toast.success(`Welcome back, ${user.fullName.split(' ')[0]}!`);
      navigate(location.state?.from ?? (isAdmin(user) ? '/admin' : isRecruiter(user) ? '/dashboard' : '/my/applications'), { replace: true });
    } catch (err) {
      setError(err.status === 401 ? new Error('Wrong email or password.') : err);
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthLayout>
      <form className="auth-card" onSubmit={submit}>
        <span className="eyebrow">Welcome back</span>
        <h1>Log in to HireAI</h1>
        <p className="muted">Pick up right where your agents left off.</p>
        <ErrorBox error={error} />
        <label className="field">
          <span>Email</span>
          <input type="email" required autoComplete="email" value={email} onChange={e => setEmail(e.target.value)} />
        </label>
        <label className="field">
          <span>Password</span>
          <input type="password" required autoComplete="current-password" value={password} onChange={e => setPassword(e.target.value)} />
        </label>
        <button className="btn btn-primary btn-lg btn-block" disabled={busy}>{busy ? 'Logging in…' : 'Log in'}</button>
        <p className="muted center">No account? <Link to="/register">Sign up</Link></p>
      </form>
    </AuthLayout>
  );
}
