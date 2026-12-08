import { useState } from 'react';
import { humanize } from '../utils/format.js';

/* Dependency-free SVG charts tuned to the HireAI palette. */

const DECISION_COLORS = { STRONG_HIRE: '#059669', HIRE: '#10b981', HOLD: '#f59e0b', NO_HIRE: '#f43f5e' };

/** Donut chart. data: [{ key, label, value, color }]. Hover a slice or legend row to highlight it. */
export function Donut({ data, centerLabel = 'total', size = 168 }) {
  const [hover, setHover] = useState(null);
  const total = data.reduce((s, d) => s + d.value, 0);
  const r = 62, c = 2 * Math.PI * r, stroke = 22;
  let offset = 0;
  const focused = hover != null ? data.find(d => d.key === hover) : null;

  return (
    <div className="donut">
      <svg viewBox="0 0 168 168" width={size} height={size} role="img"
        aria-label={data.map(d => `${d.label}: ${d.value}`).join(', ')}>
        <circle cx="84" cy="84" r={r} fill="none" stroke="var(--surface-3)" strokeWidth={stroke} />
        {total > 0 && data.map(d => {
          const len = (d.value / total) * c;
          const gap = data.filter(x => x.value > 0).length > 1 ? 3 : 0;
          const el = d.value > 0 && (
            <circle key={d.key} cx="84" cy="84" r={r} fill="none" stroke={d.color} strokeWidth={hover === d.key ? stroke + 6 : stroke}
              strokeDasharray={`${Math.max(0, len - gap)} ${c}`} strokeDashoffset={-offset} transform="rotate(-90 84 84)"
              className="donut-slice" opacity={hover && hover !== d.key ? 0.35 : 1}
              onMouseEnter={() => setHover(d.key)} onMouseLeave={() => setHover(null)} />
          );
          offset += len;
          return el;
        })}
        <text x="84" y="82" textAnchor="middle" className="donut-value">{focused ? focused.value : total}</text>
        <text x="84" y="102" textAnchor="middle" className="donut-caption">{focused ? focused.label : centerLabel}</text>
      </svg>
      <ul className="legend">
        {data.map(d => (
          <li key={d.key} className={hover === d.key ? 'active' : ''} onMouseEnter={() => setHover(d.key)} onMouseLeave={() => setHover(null)}>
            <span className="legend-swatch" style={{ background: d.color }} />
            <span className="legend-label">{d.label}</span>
            <strong>{d.value}</strong>
            <span className="muted small">{total ? Math.round((d.value / total) * 100) : 0}%</span>
          </li>
        ))}
      </ul>
    </div>
  );
}

export function decisionDonutData(decisions = {}) {
  return ['STRONG_HIRE', 'HIRE', 'HOLD', 'NO_HIRE'].map(k => ({ key: k, label: humanize(k), value: decisions[k] ?? 0, color: DECISION_COLORS[k] }));
}

/** Radar chart for 0-100 scores. axes: [{ label, value, weight }]. */
export function Radar({ axes, size = 260 }) {
  const n = axes.length;
  const cx = 130, cy = 122, R = 86;
  const point = (i, v) => {
    const a = -Math.PI / 2 + (i * 2 * Math.PI) / n;
    return [cx + Math.cos(a) * R * (v / 100), cy + Math.sin(a) * R * (v / 100)];
  };
  const poly = axes.map((ax, i) => point(i, Math.max(0, Math.min(100, ax.value ?? 0))).join(',')).join(' ');
  return (
    <svg className="radar" viewBox="-56 0 372 250" width={size * 372 / 260} height={size * 250 / 260} role="img"
      aria-label={axes.map(a => `${a.label} ${Math.round(a.value)}`).join(', ')}>
      <defs>
        <linearGradient id="radarFill" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0%" stopColor="#2563eb" stopOpacity=".45" /><stop offset="100%" stopColor="#06b6d4" stopOpacity=".3" />
        </linearGradient>
      </defs>
      {[25, 50, 75, 100].map(level => (
        <polygon key={level} points={axes.map((_, i) => point(i, level).join(',')).join(' ')} className="radar-grid" />
      ))}
      {axes.map((_, i) => { const [x, y] = point(i, 100); return <line key={i} x1={cx} y1={cy} x2={x} y2={y} className="radar-grid" />; })}
      <polygon points={poly} fill="url(#radarFill)" stroke="#0369a1" strokeWidth="2" strokeLinejoin="round" className="radar-shape" />
      {axes.map((ax, i) => {
        const [x, y] = point(i, ax.value ?? 0);
        const [lx, ly] = point(i, 124);
        return (
          <g key={ax.label}>
            <circle cx={x} cy={y} r="4.5" fill="#fff" stroke="#0369a1" strokeWidth="2" />
            <text x={lx} y={ly} textAnchor={Math.abs(lx - cx) < 4 ? 'middle' : lx > cx ? 'start' : 'end'} className="radar-label">
              {ax.label}
              <tspan x={lx} dy="14" className="radar-value">{Math.round(ax.value ?? 0)}{ax.weight ? ` · ${ax.weight}` : ''}</tspan>
            </text>
          </g>
        );
      })}
    </svg>
  );
}

/** Horizontal funnel: each stage's bar is centred and sized relative to the first stage, with drop-off between stages. */
export function Funnel({ stages }) {
  const max = Math.max(1, ...stages.map(s => s.count));
  return (
    <ol className="funnel">
      {stages.map((s, i) => {
        const prev = i > 0 ? stages[i - 1].count : null;
        const conv = prev ? Math.round((s.count / prev) * 100) : null;
        return (
          <li key={s.key}>
            <div className="funnel-meta">
              <span className="funnel-label">{s.label}</span>
              {s.agent && <span className="funnel-agent">{s.agent}</span>}
            </div>
            <div className="funnel-track">
              <div className="funnel-bar" style={{ width: `${Math.max(3, (s.count / max) * 100)}%`, '--i': i }}>
                <strong>{s.count}</strong>
              </div>
            </div>
            <span className={`funnel-conv ${conv != null && conv < 50 ? 'low' : ''}`}>{conv == null ? '' : `${conv}%`}</span>
          </li>
        );
      })}
    </ol>
  );
}
