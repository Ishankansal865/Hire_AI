import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { isAdmin, isCandidate, isRecruiter, useAuth } from '../context/AuthContext.jsx';
import { useUi } from '../context/UiContext.jsx';
import { humanize } from '../utils/format.js';
import Icon from './Icon.jsx';
import { Avatar } from './ui.jsx';
import NotificationBell from './NotificationBell.jsx';

const RECRUITER_NAV = [
  ['Overview', [['/dashboard', 'Dashboard', 'dashboard'], ['/jobs', 'Jobs', 'briefcase'], ['/candidates', 'Candidates', 'users'], ['/schedule', 'Schedule', 'calendar']]],
  ['AI agents', [
    ['/resume-analyzer', 'Resume Analyzer', 'file'],
    ['/matching', 'AI Matching', 'target'],
    ['/interviews', 'AI Interview', 'mic'],
    ['/evaluations', 'Interview Evaluation', 'clipboard'],
    ['/analytics', 'Analytics', 'chart'],
  ]],
];

const CANDIDATE_NAV = [
  ['Find work', [['/jobs', 'Jobs', 'briefcase'], ['/my/applications', 'My applications', 'inbox'], ['/schedule', 'My interviews', 'calendar']]],
  ['AI tools', [['/interviews', 'AI Interview', 'mic'], ['/resume-analyzer', 'Resume Analyzer', 'file']]],
];

const ADMIN_NAV = [
  ['Administration', [['/admin', 'Overview', 'dashboard'], ['/admin/users', 'Users', 'users'], ['/admin/settings', 'Settings', 'settings']]],
  ['Explore', [['/jobs', 'Job board', 'briefcase']]],
];

const PUBLIC_NAV = [['Explore', [['/jobs', 'Jobs', 'briefcase']]]];

/** True on phone-sized screens, where the top bar replaces the sidebar (matches the 900px CSS breakpoint). */
function useIsMobile() {
  const query = '(max-width: 900px)';
  const [mobile, setMobile] = useState(() => window.matchMedia?.(query).matches ?? false);
  useEffect(() => {
    const mq = window.matchMedia?.(query);
    if (!mq) return undefined;
    const on = () => setMobile(mq.matches);
    mq.addEventListener('change', on);
    return () => mq.removeEventListener('change', on);
  }, []);
  return mobile;
}

/** Hides the app chrome on the split-screen login and sign-up pages. */
const BARE = ['/login', '/register'];

export default function Layout() {
  const { user, loading, logout } = useAuth();
  const { isDark, toggleTheme, openPalette, toast } = useUi();
  const navigate = useNavigate();
  const location = useLocation();
  const [open, setOpen] = useState(false);
  useEffect(() => setOpen(false), [location.pathname]);
  const mobile = useIsMobile();

  if (BARE.includes(location.pathname)) {
    return <main className="container auth-container"><Outlet /></main>;
  }
  // Logged-out visitors get the full-width landing page at "/"
  if (location.pathname === '/' && !user && !loading) {
    return <Outlet />;
  }

  const nav = isAdmin(user) ? ADMIN_NAV : isRecruiter(user) ? RECRUITER_NAV : isCandidate(user) ? CANDIDATE_NAV : PUBLIC_NAV;

  return (
    <div className="shell">
      <aside className={`sidebar ${open ? 'open' : ''}`}>
        <div className="side-top">
          <NavLink to="/" className="brand"><span className="brand-mark">H</span><span className="brand-text">Hire<span className="brand-ai">AI</span></span></NavLink>
          {user && !mobile && <NotificationBell className="bell-side" />}
        </div>
        <button className="side-search" onClick={openPalette}>
          <Icon name="search" size={15} /><span>Search…</span><kbd>Ctrl K</kbd>
        </button>
        {nav.map(([section, links]) => (
          <div key={section} className="stack-sm">
            <div className="side-section">{section}</div>
            <nav className="side-nav">
              {links.map(([to, label, icon]) => (
                <NavLink key={to} to={to} end={to === '/admin'} className={({ isActive }) => `side-link ${isActive ? 'active' : ''}`}>
                  <Icon name={icon} size={18} />{label}
                </NavLink>
              ))}
            </nav>
          </div>
        ))}
        <div className="side-promo" style={{ marginTop: 'auto' }}>
          <strong><Icon name="sparkles" size={15} /> 7 AI agents on duty</strong>
          <span>Job, Resume, Matching, Interview, Evaluation, Recommendation and Analytics.</span>
          <div className="agent-dots"><span /><span /><span /><span /><span /><span /><span /></div>
        </div>
        <div className="side-foot">
          {user ? (
            <>
              <div className="side-user">
                <Avatar name={user.fullName} size={34} />
                <div>
                  <strong>{user.fullName}</strong>
                  <span>{humanize(user.role)}{user.company ? ` · ${user.company}` : ''}</span>
                </div>
              </div>
              <div className="row gap-sm">
                <button className="side-btn grow" onClick={() => { logout(); toast.info('Logged out', 'See you soon.'); navigate('/'); }}><Icon name="logout" size={15} />Log out</button>
                <button className="side-btn side-icon-btn" onClick={toggleTheme} aria-label={isDark ? 'Switch to light mode' : 'Switch to dark mode'} title={isDark ? 'Light mode' : 'Dark mode'}>
                  <Icon name={isDark ? 'sun' : 'moon'} size={16} />
                </button>
              </div>
            </>
          ) : (
            <>
              <NavLink to="/login" className="side-btn">Log in</NavLink>
              <NavLink to="/register" className="side-btn side-btn-primary">Create free account</NavLink>
              <button className="side-btn" onClick={toggleTheme}><Icon name={isDark ? 'sun' : 'moon'} size={15} />{isDark ? 'Light mode' : 'Dark mode'}</button>
            </>
          )}
        </div>
      </aside>
      {open && <div className="scrim" onClick={() => setOpen(false)} />}
      <div className="main-col">
        <header className="mobile-bar">
          <button className="btn btn-ghost btn-sm" aria-label="Open menu" onClick={() => setOpen(true)}><Icon name="menu" /></button>
          <span className="brand"><span className="brand-mark">H</span><span className="brand-text">Hire<span className="brand-ai">AI</span></span></span>
          <span className="grow" />
          <button className="btn btn-ghost btn-sm" aria-label="Search" onClick={openPalette}><Icon name="search" /></button>
          {user && mobile && <NotificationBell className="bell-mobile" />}
          <button className="btn btn-ghost btn-sm" aria-label="Toggle theme" onClick={toggleTheme}><Icon name={isDark ? 'sun' : 'moon'} /></button>
        </header>
        <main className="container" key={location.pathname}>
          <Outlet />
        </main>
      </div>
    </div>
  );
}
