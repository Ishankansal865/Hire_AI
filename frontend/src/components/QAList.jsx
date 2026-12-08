import { dateTime, humanize } from '../utils/format.js';

/** Interview questions with answers and (once evaluated) the per-answer score and feedback. */
export default function QAList({ questions }) {
  if (!questions?.length) return <p className="muted">No questions asked yet.</p>;
  return (
    <ol className="qa">
      {questions.map(q => (
        <li key={q.sequence}>
          <div className="row between wrap gap-sm">
            <span className="bubble-tag">Q{q.sequence} · {humanize(q.category)}</span>
            <span className="muted small">{dateTime(q.askedAt)}</span>
          </div>
          <p className="qa-q">{q.question}</p>
          <p className={`qa-a prewrap ${q.answer ? '' : 'muted'}`}>{q.answer || 'Not answered'}</p>
          {q.score != null && (
            <div className="qa-feedback">
              <span className={`badge ${q.score >= 7 ? 'badge-good' : q.score >= 5 ? 'badge-warn' : 'badge-bad'}`}>{q.score}/10</span>
              <span>{q.feedback}</span>
            </div>
          )}
        </li>
      ))}
    </ol>
  );
}
