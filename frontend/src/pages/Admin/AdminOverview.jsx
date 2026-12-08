import { Link } from 'react-router-dom';
import { adminApi } from '../../api/index.js';
import { useLoad } from '../../hooks/useLoad.js';
import { humanize, relative } from '../../utils/format.js';
import { Badge, Card, ErrorBox, PageHeader, Stat } from '../../components/ui.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';
import Icon from '../../components/Icon.jsx';
import { SystemFacts } from './AdminSettings.jsx';

/** Admin home: accounts, platform activity and the health of the seven AI agents. */
export default function AdminOverview() {
  const { data: d, error, loading, reload } = useLoad(() => adminApi.overview(), [], { interval: 10000 });
  const users = d ? Object.values(d.usersByRole).reduce((a, b) => a + b, 0) : 0;

  return (
    <>
      <PageHeader eyebrow="Administration" title="Platform overview"
        subtitle="Accounts, activity and the health of the AI agents, refreshed every few seconds."
        actions={<div className="row gap-sm wrap">
          <Link className="btn" to="/admin/settings"><Icon name="settings" size={16} />Settings</Link>
          <Link className="btn btn-primary" to="/admin/users"><Icon name="users" size={16} />Manage users</Link>
        </div>} />
      <ErrorBox error={error} onRetry={reload} />
      {loading && !d ? <SkeletonPage /> : d && (
        <div className="stack">
          <div className="stats">
            <Stat label="Users" value={users} hint={d.disabledUsers ? `${d.disabledUsers} disabled` : 'all active'} icon="users" tone="indigo" />
            <Stat label="Recruiters" value={d.usersByRole.RECRUITER ?? 0} hint={`${d.jobs} jobs posted`} icon="briefcase" tone="sky" />
            <Stat label="Candidates" value={d.usersByRole.CANDIDATE ?? 0} hint={`${d.applications} applications`} icon="user" tone="violet" />
            <Stat label="Interviews" value={d.interviews} hint={`${d.scheduledRounds} rounds scheduled`} icon="mic" tone="pink" />
          </div>

          <div className="dash-grid">
            <div className="stack">
              <Card title="AI agent health" icon="bot" className="table-card"
                actions={<span className={`badge ${d.failedAgentRuns ? 'badge-bad' : 'badge-good'}`}><span className="badge-dot" />
                  {d.failedAgentRuns ? `${d.failedAgentRuns} failed runs` : 'No failures'}</span>}>
                {!d.agents.length ? <p className="muted pad">No agent has run yet. Runs appear here once jobs and applications come in.</p> : (
                  <table className="table">
                    <thead><tr><th>Agent</th><th className="num">Runs</th><th className="num">Fallback</th><th className="num">Failed</th><th className="num">Avg time</th></tr></thead>
                    <tbody>
                      {d.agents.map(a => (
                        <tr key={a.agent}>
                          <td><strong>{humanize(a.agent)}</strong></td>
                          <td className="num">{a.runs}</td>
                          <td className="num">{a.fallbackRuns}</td>
                          <td className={`num ${a.failedRuns ? 'text-bad' : ''}`}>{a.failedRuns}</td>
                          <td className="num">{a.avgMs == null ? '–' : `${Math.round(a.avgMs)} ms`}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </Card>

              <Card title="Recent agent runs" icon="zap">
                {!d.recentRuns.length ? <p className="muted">Nothing yet.</p> : (
                  <ul className="list">
                    {d.recentRuns.slice(0, 12).map(r => (
                      <li key={r.id}>
                        <div>
                          <strong>{humanize(r.agent)}</strong>
                          <div className="muted small">{humanize(r.subjectType)} #{r.subjectId} · {relative(r.at)}{r.durationMs != null ? ` · ${r.durationMs} ms` : ''}</div>
                          {r.errorMessage && <div className="text-bad small">{r.errorMessage}</div>}
                        </div>
                        <Badge value={r.status} />
                      </li>
                    ))}
                  </ul>
                )}
              </Card>
            </div>
            <div className="stack">
              <Card title="System" icon="shield"><SystemFacts system={d.system} /></Card>
              <Card title="Accounts by role" icon="users">
                <ul className="list">
                  {['ADMIN', 'RECRUITER', 'CANDIDATE'].map(r => (
                    <li key={r}><Badge value={r} /><strong>{d.usersByRole[r] ?? 0}</strong></li>
                  ))}
                  <li><span className="muted">Disabled accounts</span><strong>{d.disabledUsers}</strong></li>
                </ul>
              </Card>
            </div>
          </div>
        </div>
      )}
    </>
  );
}
