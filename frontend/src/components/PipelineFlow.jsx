import { Link } from 'react-router-dom';
import { CountUp } from './ui.jsx';

// Where each pipeline stage lives in the app, so the flow diagram doubles as navigation.
const STAGE_LINKS = {
  jobs: '/jobs', published: '/jobs', applied: '/candidates', resume: '/resume-analyzer', matched: '/matching',
  shortlisted: '/matching', interviewed: '/interviews', evaluated: '/evaluations', recommended: '/evaluations',
  hired: '/candidates',
};

const ACTOR = { jobs: '👨‍💼 Recruiter', applied: '👨‍🎓 Candidate' };

const AGENT_ICON = {
  'Job Agent': '🤖', 'Resume Agent': '📄', 'Matching Agent': '🎯', 'Interview Agent': '🎤',
  'Evaluation Agent': '🧪', 'Recommendation Agent': '🧑‍💼',
};

/**
 * The HireAI end-to-end flow:
 * Recruiter → Create Job → Job Agent → Job Published → Candidate Applies → Resume Agent → Resume Analysis
 * → Matching Agent → Match Ranking → Candidate Shortlisted → Interview Agent → Real-time AI Interview
 * → Evaluation Agent → Interview Report → Recommendation Agent → Hiring Recommendation
 * → Analytics Agent → Recruiter Dashboard
 *
 * An agent badge pulses when work is queued in front of it (its stage count is behind the stage before it).
 */
export default function PipelineFlow({ stages }) {
  if (!stages?.length) return null;
  const max = Math.max(1, ...stages.filter(s => s.key !== 'jobs' && s.key !== 'published').map(s => s.count));
  const waitingFor = {
    published: stages[0].count > stages[1].count,
    resume: count('applied') > count('resume'),
    matched: count('resume') > count('matched'),
    evaluated: count('interviewed') > count('evaluated'),
    recommended: count('evaluated') > count('recommended'),
  };
  function count(key) { return stages.find(s => s.key === key)?.count ?? 0; }

  return (
    <ol className="flow">
      {stages.map((s, i) => {
        const isJob = s.key === 'jobs' || s.key === 'published';
        const width = isJob ? 100 : Math.max(4, (s.count / max) * 100);
        const working = waitingFor[s.key];
        return (
          <li key={s.key} className="flow-step">
            {ACTOR[s.key] && <div className="flow-actor">{ACTOR[s.key]}</div>}
            {s.agent && (
              <div className={`flow-agent ${working ? 'working' : ''}`} title={working ? `${s.agent} is working` : s.agent}>
                {AGENT_ICON[s.agent] ?? '⚙️'} {s.agent}{working && <span className="live-dot" />}
              </div>
            )}
            <Link to={STAGE_LINKS[s.key] ?? '/dashboard'} className="flow-node">
              <span className="flow-label">{s.label}</span>
              <span className="flow-count"><CountUp value={s.count} /></span>
              {!isJob && <span className="flow-bar"><span style={{ width: `${width}%` }} /></span>}
            </Link>
            {i < stages.length - 1 && <div className="flow-arrow" aria-hidden="true" />}
          </li>
        );
      })}
      <li className="flow-step">
        <div className="flow-arrow" aria-hidden="true" />
        <div className="flow-agent">📊 Analytics Agent</div>
        <Link to="/analytics" className="flow-node flow-node-final">
          <span className="flow-label">Recruiter Dashboard</span>
          <span className="flow-count">→</span>
        </Link>
      </li>
    </ol>
  );
}
