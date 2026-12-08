import { useEffect, useId, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { humanize, score } from '../utils/format.js';
import Icon from './Icon.jsx';

const TONE = {
  // job
  PROCESSING: 'info', REVIEW: 'warn', PUBLISHED: 'good', CLOSED: 'muted',
  // application
  SUBMITTED: 'info', RESUME_ANALYZED: 'info', MATCHED: 'muted', SHORTLISTED: 'accent',
  INTERVIEWING: 'accent', INTERVIEWED: 'info', EVALUATED: 'info', RECOMMENDED: 'warn',
  HIRED: 'good', REJECTED: 'bad',
  // interview
  SCHEDULED: 'accent', IN_PROGRESS: 'warn', COMPLETED: 'good', CANCELLED: 'muted',
  // decision
  // agent runs and accounts
  SUCCESS: 'good', FALLBACK: 'warn', FAILED: 'bad', ADMIN: 'accent', RECRUITER: 'info', CANDIDATE: 'muted',
  STRONG_HIRE: 'good', HIRE: 'good', HOLD: 'warn', NO_HIRE: 'bad',
};

const LIVE = new Set(['PROCESSING', 'SUBMITTED', 'RESUME_ANALYZED', 'INTERVIEWING', 'IN_PROGRESS', 'INTERVIEWED', 'EVALUATED']);

export function Badge({ value, children }) {
  if (!value && !children) return null;
  return (
    <span className={`badge badge-${TONE[value] ?? 'muted'} ${LIVE.has(value) ? 'badge-live' : ''}`}>
      <span className="badge-dot" />{children ?? humanize(value)}
    </span>
  );
}

export function Spinner({ label }) {
  return (
    <div className="spinner-row">
      <span className="spinner" aria-hidden="true" />
      {label && <span>{label}</span>}
    </div>
  );
}

export function ErrorBox({ error, onRetry }) {
  if (!error) return null;
  return (
    <div className="alert alert-bad" role="alert">
      <span className="row gap-sm"><Icon name="x" size={16} />{error.message ?? String(error)}</span>
      {onRetry && <button className="btn btn-sm" onClick={() => onRetry()}>Retry</button>}
    </div>
  );
}

export function Empty({ title, icon = 'inbox', children }) {
  return (
    <div className="empty">
      <span className="empty-icon"><Icon name={icon} size={26} /></span>
      <strong>{title}</strong>
      {children && <div className="muted">{children}</div>}
    </div>
  );
}

const toneFor = v => (v >= 70 ? 'good' : v >= 55 ? 'warn' : 'bad');

export function ScoreBar({ label, value, weight }) {
  const v = value == null ? 0 : Math.max(0, Math.min(100, value));
  return (
    <div className="scorebar">
      <div className="scorebar-head">
        <span>{label}{weight && <span className="muted"> · {weight}</span>}</span>
        <strong>{score(value)}</strong>
      </div>
      <div className="scorebar-track"><div className={`scorebar-fill fill-${toneFor(v)}`} style={{ width: `${v}%` }} /></div>
    </div>
  );
}

const RING_COLORS = { good: ['#10b981', '#34d399'], warn: ['#f59e0b', '#fbbf24'], bad: ['#f43f5e', '#fb7185'] };

export function ScoreRing({ value, label, size = 76 }) {
  const id = useId().replace(/:/g, '');
  const v = value == null ? 0 : Math.max(0, Math.min(100, value));
  const [from, to] = RING_COLORS[toneFor(v)];
  const r = 26, c = 2 * Math.PI * r;
  return (
    <div className="ring">
      <svg viewBox="0 0 64 64" width={size} height={size}>
        <defs>
          <linearGradient id={`rg${id}`} x1="0" y1="0" x2="1" y2="1">
            <stop offset="0%" stopColor={from} /><stop offset="100%" stopColor={to} />
          </linearGradient>
        </defs>
        <circle cx="32" cy="32" r={r} className="ring-track" />
        <circle cx="32" cy="32" r={r} className="ring-fill" stroke={`url(#rg${id})`}
          strokeDasharray={`${(v / 100) * c} ${c}`} transform="rotate(-90 32 32)" />
        <text x="32" y="37.5" textAnchor="middle" className="ring-text">{score(value)}</text>
      </svg>
      {label && <span className="ring-label">{label}</span>}
    </div>
  );
}

export function Chips({ items, tone }) {
  if (!items?.length) return <span className="muted">None</span>;
  return (
    <div className="chips">
      {items.map((s, i) => <span key={i} className={`chip ${tone ? `chip-${tone}` : ''}`}>{s}</span>)}
    </div>
  );
}

export function BulletList({ items, empty = 'None' }) {
  if (!items?.length) return <p className="muted">{empty}</p>;
  return <ul className="bullets">{items.map((s, i) => <li key={i}>{s}</li>)}</ul>;
}

export function Card({ title, icon, actions, children, className = '' }) {
  return (
    <section className={`card ${className}`}>
      {(title || actions) && (
        <header className="card-head">
          {title && <h2>{icon && <span className="card-icon"><Icon name={icon} size={16} /></span>}{title}</h2>}
          {actions && <div className="row gap-sm wrap">{actions}</div>}
        </header>
      )}
      {children}
    </section>
  );
}

export function PageHeader({ title, subtitle, back, actions, eyebrow }) {
  return (
    <div className="page-head">
      <div className="page-head-text">
        {back && <Link to={back.to} className="back-link"><Icon name="arrowLeft" size={14} /> {back.label}</Link>}
        {eyebrow && <span className="eyebrow">{eyebrow}</span>}
        <h1>{title}</h1>
        {subtitle && <div className="muted subtitle">{subtitle}</div>}
      </div>
      {actions && <div className="row gap-sm wrap">{actions}</div>}
    </div>
  );
}

// ---------- new building blocks ----------

const AVATAR_GRADIENTS = [
  ['#2563eb', '#0ea5e9'], ['#0ea5e9', '#2563eb'], ['#38bdf8', '#f97316'], ['#10b981', '#0ea5e9'],
  ['#f59e0b', '#ef4444'], ['#0284c7', '#38bdf8'], ['#14b8a6', '#84cc16'],
];

/** Coloured initials avatar; the colour is stable per name. */
export function Avatar({ name, size = 34 }) {
  const n = (name || '?').trim();
  const initials = n.split(/\s+/).slice(0, 2).map(p => p[0]).join('').toUpperCase();
  let h = 0;
  for (const ch of n) h = (h * 31 + ch.charCodeAt(0)) >>> 0;
  const [a, b] = AVATAR_GRADIENTS[h % AVATAR_GRADIENTS.length];
  return (
    <span className="avatar" style={{ width: size, height: size, fontSize: size * 0.38, background: `linear-gradient(135deg, ${a}, ${b})` }}>
      {initials}
    </span>
  );
}

/** Avatar + name + sub-line, used in tables and lists. */
export function Person({ name, sub, to, size }) {
  const label = to ? <Link to={to} className="strong person-name">{name}</Link> : <strong className="person-name">{name}</strong>;
  return (
    <div className="person">
      <Avatar name={name} size={size} />
      <div className="person-text">{label}{sub && <span className="muted small">{sub}</span>}</div>
    </div>
  );
}

/** Animates a number from its previous value to the new one. */
export function CountUp({ value, decimals = 0 }) {
  const [shown, setShown] = useState(value ?? 0);
  const from = useRef(value ?? 0);
  useEffect(() => {
    if (value == null) return;
    const start = performance.now(), a = from.current, b = value, dur = 700;
    let raf;
    const tick = t => {
      const p = Math.min(1, (t - start) / dur);
      const eased = 1 - Math.pow(1 - p, 3);
      setShown(a + (b - a) * eased);
      if (p < 1) raf = requestAnimationFrame(tick);
      else from.current = b;
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [value]);
  if (value == null) return '–';
  return shown.toFixed(decimals);
}

/** KPI tile with an icon chip. */
export function Stat({ label, value, hint, icon = 'chart', tone = 'indigo', decimals = 0 }) {
  return (
    <div className={`stat stat-${tone}`}>
      <div className="stat-top">
        <span className="stat-label">{label}</span>
        <span className="stat-icon"><Icon name={icon} size={17} /></span>
      </div>
      <span className="stat-value">{typeof value === 'number' ? <CountUp value={value} decimals={decimals} /> : value}</span>
      {hint && <span className="muted small">{hint}</span>}
    </div>
  );
}
