import { useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { applicationsApi, candidatesApi, jobsApi } from '../api/index.js';
import { isAdmin, isCandidate, isRecruiter, useAuth } from '../context/AuthContext.jsx';
import { useUi } from '../context/UiContext.jsx';
import Icon from './Icon.jsx';
import { Avatar } from './ui.jsx';

const RECRUITER_PAGES = [
  ['Dashboard', '/dashboard', 'dashboard'], ['Jobs', '/jobs', 'briefcase'], ['Create a job', '/jobs/new', 'plus'],
  ['Candidates', '/candidates', 'users'], ['Resume Analyzer', '/resume-analyzer', 'file'], ['AI Matching', '/matching', 'target'],
  ['AI Interview', '/interviews', 'mic'], ['Interview Evaluation', '/evaluations', 'clipboard'], ['Analytics', '/analytics', 'chart'],
];
const CANDIDATE_PAGES = [
  ['Find jobs', '/jobs', 'briefcase'], ['My applications', '/my/applications', 'inbox'],
  ['AI Interview', '/interviews', 'mic'], ['Resume Analyzer', '/resume-analyzer', 'file'],
];
const ADMIN_PAGES = [
  ['Admin overview', '/admin', 'dashboard'], ['Manage users', '/admin/users', 'users'], ['Platform settings', '/admin/settings', 'settings'], ['Job board', '/jobs', 'briefcase'],
];
const PUBLIC_PAGES = [['Find jobs', '/jobs', 'briefcase'], ['Log in', '/login', 'user'], ['Create account', '/register', 'sparkles'], ['Home', '/', 'zap']];

/** Ctrl+K / ⌘K: jump to any page, job or candidate. */
export default function CommandPalette() {
  const { paletteOpen, closePalette, toggleTheme, isDark } = useUi();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [query, setQuery] = useState('');
  const [active, setActive] = useState(0);
  const [records, setRecords] = useState([]);
  const inputRef = useRef(null);
  const listRef = useRef(null);

  // Load searchable records each time the palette opens
  useEffect(() => {
    if (!paletteOpen) return;
    setQuery(''); setActive(0);
    setTimeout(() => inputRef.current?.focus(), 0);
    let cancelled = false;
    const load = async () => {
      const out = [];
      try {
        if (isRecruiter(user)) {
          const [jobs, cands] = await Promise.all([jobsApi.mine(), candidatesApi.list()]);
          jobs.forEach(j => out.push({ group: 'Jobs', label: j.title, hint: j.status.toLowerCase(), to: `/jobs/${j.id}`, icon: 'briefcase' }));
          cands.forEach(c => out.push({ group: 'Candidates', label: c.name, hint: c.headline || c.latestJobTitle, to: `/candidates/${c.candidateId}`, person: true }));
        } else {
          const [page, mine] = await Promise.all([jobsApi.publicList(0, 50), isCandidate(user) ? applicationsApi.mine() : Promise.resolve([])]);
          page.content.forEach(j => out.push({ group: 'Jobs', label: j.title, hint: j.company || j.location, to: `/jobs/${j.id}`, icon: 'briefcase' }));
          mine.forEach(a => out.push({ group: 'My applications', label: a.jobTitle, hint: a.status.toLowerCase().replace(/_/g, ' '), to: '/my/applications', icon: 'inbox' }));
        }
      } catch { /* offline: pages only */ }
      if (!cancelled) setRecords(out);
    };
    load();
    return () => { cancelled = true; };
  }, [paletteOpen, user]);

  const items = useMemo(() => {
    const pages = (isAdmin(user) ? ADMIN_PAGES : isRecruiter(user) ? RECRUITER_PAGES : isCandidate(user) ? CANDIDATE_PAGES : PUBLIC_PAGES)
      .map(([label, to, icon]) => ({ group: 'Go to', label, to, icon }));
    const actions = [{ group: 'Actions', label: isDark ? 'Switch to light mode' : 'Switch to dark mode', action: toggleTheme, icon: isDark ? 'sun' : 'moon' }];
    const q = query.trim().toLowerCase();
    if (!q) {
      const top = g => records.filter(r => r.group === g).slice(0, 5);
      return [...pages, ...top('Jobs'), ...top('Candidates'), ...top('My applications'), ...actions];
    }
    const all = [...pages, ...records, ...actions];
    return all.filter(i => `${i.label} ${i.hint ?? ''} ${i.group}`.toLowerCase().includes(q)).slice(0, 30);
  }, [query, records, user, isDark, toggleTheme]);

  useEffect(() => { setActive(0); }, [query]);
  useEffect(() => {
    listRef.current?.querySelector(`[data-idx="${active}"]`)?.scrollIntoView({ block: 'nearest' });
  }, [active]);

  if (!paletteOpen) return null;

  const run = item => {
    if (!item) return;
    closePalette();
    if (item.action) item.action(); else navigate(item.to);
  };
  const onKey = e => {
    if (e.key === 'ArrowDown') { e.preventDefault(); setActive(a => Math.min(items.length - 1, a + 1)); }
    else if (e.key === 'ArrowUp') { e.preventDefault(); setActive(a => Math.max(0, a - 1)); }
    else if (e.key === 'Enter') { e.preventDefault(); run(items[active]); }
    else if (e.key === 'Escape') closePalette();
  };

  let lastGroup = null;
  return (
    <div className="modal-backdrop palette-backdrop" onMouseDown={closePalette}>
      <div className="palette" role="dialog" aria-label="Quick search" onMouseDown={e => e.stopPropagation()}>
        <div className="palette-input">
          <Icon name="search" size={18} />
          <input ref={inputRef} value={query} onChange={e => setQuery(e.target.value)} onKeyDown={onKey}
            placeholder={isRecruiter(user) ? 'Search pages, jobs and candidates…' : 'Search pages and jobs…'} aria-label="Search" />
          <kbd>Esc</kbd>
        </div>
        <ul className="palette-list" ref={listRef}>
          {items.length === 0 && <li className="palette-empty">No results for "{query}"</li>}
          {items.map((item, i) => {
            const header = item.group !== lastGroup ? <li key={`g-${item.group}`} className="palette-group">{item.group}</li> : null;
            lastGroup = item.group;
            return [header, (
              <li key={`${item.group}-${item.label}-${i}`} data-idx={i} className={`palette-item ${i === active ? 'active' : ''}`}
                onMouseEnter={() => setActive(i)} onClick={() => run(item)}>
                {item.person ? <Avatar name={item.label} size={26} /> : <span className="palette-icon"><Icon name={item.icon} size={16} /></span>}
                <span className="palette-label">{item.label}</span>
                {item.hint && <span className="palette-hint">{item.hint}</span>}
                {i === active && <Icon name="arrowRight" size={15} className="palette-go" />}
              </li>
            )];
          })}
        </ul>
        <div className="palette-foot"><span><kbd>↑</kbd><kbd>↓</kbd> navigate</span><span><kbd>Enter</kbd> open</span><span><kbd>Ctrl</kbd><kbd>K</kbd> toggle</span></div>
      </div>
    </div>
  );
}
