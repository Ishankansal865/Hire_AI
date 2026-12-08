import { Link } from 'react-router-dom';
import { analyticsApi } from '../../api/index.js';
import { useAuth } from '../../context/AuthContext.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { pct, score } from '../../utils/format.js';
import { Badge, Card, Empty, ErrorBox, Person, Stat } from '../../components/ui.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';
import PipelineFlow from '../../components/PipelineFlow.jsx';
import Icon from '../../components/Icon.jsx';

function greeting() {
  const h = new Date().getHours();
  return h < 12 ? 'Good morning' : h < 17 ? 'Good afternoon' : 'Good evening';
}

/** Recruiter home: the live HireAI pipeline plus the candidates who need a decision. */
export default function Dashboard() {
  const { user } = useAuth();
  const { data: d, error, loading, reload } = useLoad(() => analyticsApi.dashboard(false), [], { interval: 8000 });

  const attention = (d?.jobs ?? []).flatMap(j => (j.topCandidates ?? [])
    .filter(c => ['RECOMMENDED', 'EVALUATED'].includes(c.status))
    .map(c => ({ ...c, jobTitle: j.title })));
  const firstName = user?.fullName?.split(' ')[0] ?? '';

  return (
    <>
      <section className="welcome">
        <div>
          <h1>{greeting()}, {firstName} 👋</h1>
          <p>
            {d && attention.length > 0
              ? `${attention.length} candidate${attention.length === 1 ? ' is' : 's are'} waiting for your decision. Your agents handled the rest.`
              : 'Your AI agents are screening, ranking and interviewing candidates in the background.'}
          </p>
        </div>
        <div className="row gap-sm wrap">
          <Link className="btn" to="/analytics"><Icon name="chart" size={16} />Analytics</Link>
          <Link className="btn btn-primary" to="/jobs/new"><Icon name="plus" size={16} />Create job</Link>
        </div>
      </section>

      <ErrorBox error={error} onRetry={reload} />
      {loading && !d ? <SkeletonPage /> : d && (
        d.totals.jobs === 0 ? (
          <Empty title="Start your pipeline" icon="briefcase">
            <Link to="/jobs/new">Create your first job</Link>. The Job Agent will polish and publish it, and candidates can start applying.
          </Empty>
        ) : (
          <div className="dash-grid">
            <div className="stack">
              <div className="stats stats-3">
                <Stat label="Open jobs" value={d.totals.publishedJobs} hint={`${d.totals.jobs} total`} icon="briefcase" tone="indigo" />
                <Stat label="Applications" value={d.totals.applications} hint={`avg match ${score(d.avgMatchScore)}`} icon="users" tone="sky" />
                <Stat label="Shortlisted" value={d.totals.shortlisted} hint={`${pct(d.shortlistRate)} of applicants`} icon="target" tone="violet" />
                <Stat label="Interviews done" value={d.totals.interviewsCompleted} hint={`avg score ${score(d.avgInterviewScore)}`} icon="mic" tone="pink" />
                <Stat label="Recommended" value={d.totals.recommendedHires} hint="Hire or Strong hire" icon="sparkles" tone="amber" />
                <Stat label="Hired" value={d.totals.hired} hint="final human decisions" icon="trophy" tone="green" />
              </div>

              <Card title="Needs your decision" icon="clipboard"
                actions={attention.length > 0 && <span className="badge badge-warn badge-live"><span className="badge-dot" />{attention.length} waiting</span>}>
                {!attention.length ? <p className="muted">No candidates waiting. Recommendations appear here after the AI interview is evaluated.</p> : (
                  <ul className="list">
                    {attention.map(c => (
                      <li key={c.applicationId}>
                        <Person name={c.name} to={`/applications/${c.applicationId}`}
                          sub={`${c.jobTitle} · match ${score(c.matchScore)} · interview ${score(c.interviewScore)}`} />
                        <div className="row gap-sm">
                          {c.decision ? <Badge value={c.decision} /> : <Badge value={c.status} />}
                          <Link className="btn btn-sm" to={`/applications/${c.applicationId}`}>Review</Link>
                        </div>
                      </li>
                    ))}
                  </ul>
                )}
              </Card>

              <Card title="Jobs" icon="briefcase" className="table-card" actions={<Link className="btn btn-sm" to="/jobs">All jobs</Link>}>
                <table className="table">
                  <thead><tr><th>Job</th><th>Status</th><th className="num">Applicants</th><th className="num">Shortlisted</th><th className="num hide-sm">Avg match</th></tr></thead>
                  <tbody>
                    {d.jobs.slice(0, 6).map(j => (
                      <tr key={j.jobId}>
                        <td><Link className="strong" to={`/jobs/${j.jobId}`}>{j.title}</Link></td>
                        <td><Badge value={j.status} /></td>
                        <td className="num">{j.applications}</td>
                        <td className="num">{j.shortlisted}</td>
                        <td className="num hide-sm">{score(j.avgMatchScore)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </Card>
            </div>

            <Card title="HireAI pipeline" icon="zap" className="flow-card">
              <PipelineFlow stages={d.pipeline} />
            </Card>
          </div>
        )
      )}
    </>
  );
}
