import { dateTime } from '../utils/format.js';

const shortTime = v => (v ? new Date(v).toLocaleString(undefined, { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit', hour12: false }) : dateTime(v));

const MARK = { DONE: '✓', CURRENT: '', FAILED: '!', SKIPPED: '–', PENDING: '' };

/** Per-application view of the pipeline (from the backend's `timeline` field). */
export default function Timeline({ steps, compact = false }) {
  if (!steps?.length) return null;
  return (
    <ol className={`timeline ${compact ? 'timeline-compact' : ''}`}>
      {steps.map(s => (
        <li key={s.key} className={`tl-${s.state.toLowerCase()}`}>
          <span className="tl-dot">{MARK[s.state]}</span>
          <div className="tl-body">
            <span className="tl-label">{s.label}</span>
            {!compact && (
              <span className="tl-meta muted small">
                {s.agent && <span>{s.agent}</span>}
                <span>{s.state === 'DONE' ? shortTime(s.at)
                  : s.state === 'CURRENT' ? (s.agent ? 'Working…' : 'Waiting')
                    : s.state === 'FAILED' ? 'Failed' : s.state === 'SKIPPED' ? 'Skipped' : 'Pending'}</span>
              </span>
            )}
          </div>
        </li>
      ))}
    </ol>
  );
}
