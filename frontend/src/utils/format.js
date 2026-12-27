export const humanize = s => (s ?? '')
  .toString()
  .toLowerCase()
  .split('_')
  .map(w => w.charAt(0).toUpperCase() + w.slice(1))
  .join(' ');

export const score = v => (v == null || Number.isNaN(v) ? '–' : Math.round(v));

export const pct = v => (v == null ? '–' : `${Math.round(v <= 1 ? v * 100 : v)}%`);

export const date = v => (v ? new Date(v).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' }) : '–');

export const dateTime = v => (v ? new Date(v).toLocaleString(undefined, { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }) : '–');

/** "45s", "2m 05s", "1h 10m". */
export const duration = s => {
  if (s == null) return '–';
  if (s < 60) return `${s}s`;
  if (s < 3600) return `${Math.floor(s / 60)}m ${String(s % 60).padStart(2, '0')}s`;
  return `${Math.floor(s / 3600)}h ${Math.floor((s % 3600) / 60)}m`;
};

export const experience = (min, max) => {
  if (min == null && max == null) return null;
  if (max == null) return `${min}+ yrs`;
  if (min == null) return `up to ${max} yrs`;
  return `${min}–${max} yrs`;
};

/** Statuses where an agent is still working, so the UI should keep refreshing. */
export const APP_IN_PROGRESS = ['SUBMITTED', 'RESUME_ANALYZED', 'INTERVIEWED', 'EVALUATED'];

export const FUNNEL_ORDER = ['SUBMITTED', 'RESUME_ANALYZED', 'MATCHED', 'SHORTLISTED', 'INTERVIEWING',
  'INTERVIEWED', 'EVALUATED', 'RECOMMENDED', 'HIRED', 'REJECTED'];

export const DECISION_ORDER = ['STRONG_HIRE', 'HIRE', 'HOLD', 'NO_HIRE'];

// ---------- scheduling ----------
export const ROUND_OPTIONS = [['TECHNICAL', 'Technical round'], ['HR', 'HR round'], ['MANAGERIAL', 'Managerial round'], ['FINAL', 'Final round']];
export const MODE_OPTIONS = [['ONLINE', 'Online', 'video'], ['IN_PERSON', 'In person', 'pin'], ['PHONE', 'Phone call', 'phone']];

/** "Mon, 7 Dec · 6:10 PM" in the viewer's own time zone. */
export const slotTime = v => (v ? new Date(v).toLocaleString(undefined, { weekday: 'short', day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' }).replace(',', '').replace(/ (\d{1,2}:\d\d)/, ' · $1') : '–');
export const clockTime = v => (v ? new Date(v).toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' }) : '–');
export const dayLabel = v => {
  const d = new Date(v), today = new Date(); today.setHours(0, 0, 0, 0);
  const day = new Date(d); day.setHours(0, 0, 0, 0);
  const diff = Math.round((day - today) / 86400000);
  const full = d.toLocaleDateString(undefined, { weekday: 'long', day: 'numeric', month: 'long' });
  return diff === 0 ? `Today · ${full}` : diff === 1 ? `Tomorrow · ${full}` : diff === -1 ? `Yesterday · ${full}` : full;
};

/** Value for <input type="datetime-local"> from an ISO instant, in local time. */
export const toLocalInput = v => {
  const d = v ? new Date(v) : new Date();
  const pad = n => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
};

/** "5 min ago", "in 3 hours", "2 days ago". */
export const relative = v => {
  if (!v) return '';
  const s = Math.round((new Date(v) - Date.now()) / 1000), a = Math.abs(s);
  const [n, unit] = a < 60 ? [a, 'second'] : a < 3600 ? [Math.round(a / 60), 'minute'] : a < 86400 ? [Math.round(a / 3600), 'hour'] : [Math.round(a / 86400), 'day'];
  if (a < 45) return s < 0 ? 'just now' : 'in a moment';
  const t = `${n} ${unit}${n === 1 ? '' : 's'}`;
  return s < 0 ? `${t} ago` : `in ${t}`;
};
