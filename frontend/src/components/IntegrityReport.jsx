import { duration } from '../utils/format.js';
import { Card } from './ui.jsx';

/** Recruiter's overview of how the interview answers were given. Per-answer details are in QAList. */
export default function IntegrityReport({ questions }) {
  const answered = (questions ?? []).filter(q => q.integrity);
  if (!answered.length) return null;
  const recorded = answered.filter(q => q.integrity.recorded);
  const flagged = recorded.filter(q => q.integrity.signals.length);
  const sum = key => recorded.reduce((n, q) => n + q.integrity[key], 0);
  const times = answered.map(q => q.integrity.answerSeconds).filter(s => s != null).sort((a, b) => a - b);
  const typical = times.length ? times[Math.floor((times.length - 1) / 2)] : null;

  return (
    <Card title="Interview integrity" icon="shield" actions={recorded.length > 0 && (
      <span className={`badge ${flagged.length ? 'badge-warn' : 'badge-good'}`}>
        {flagged.length ? `${flagged.length} of ${recorded.length} answers to check` : 'Nothing stands out'}
      </span>
    )}>
      {!recorded.length ? <p className="muted">Activity was not recorded for this interview.</p> : (
        <div className="stack-sm">
          <dl className="integrity-facts">
            <div><dt>Pasted text</dt><dd>{sum('pasteCount') ? `${sum('pasteCount')}× · ${sum('pastedChars')} characters` : 'None'}</dd></div>
            <div><dt>Left the page</dt><dd>{sum('leaveCount') ? `${sum('leaveCount')}× · ${duration(sum('awaySeconds'))}` : 'Never'}</dd></div>
            <div><dt>Typical answer time</dt><dd>{duration(typical)}</dd></div>
            <div><dt>Answered by voice</dt><dd>{recorded.filter(q => q.integrity.voiceUsed).length} of {recorded.length}</dd></div>
          </dl>
          {flagged.length > 0 && (
            <ul className="bullets">
              {flagged.map(q => <li key={q.sequence}><strong>Q{q.sequence}:</strong> {q.integrity.signals.join('. ')}.</li>)}
            </ul>
          )}
          {recorded.length < answered.length && <p className="muted small">Activity was not recorded for {answered.length - recorded.length} of {answered.length} answers.</p>}
        </div>
      )}
      <p className="muted small integrity-note">These are hints, not proof of cheating: there can be ordinary reasons for each one, and a second device cannot be detected. They do not affect the AI scores. If something looks unusual, ask the candidate about it.</p>
    </Card>
  );
}
