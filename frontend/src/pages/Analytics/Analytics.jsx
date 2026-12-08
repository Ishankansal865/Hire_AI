import { useState } from 'react';
import { Link } from 'react-router-dom';
import { analyticsApi } from '../../api/index.js';
import PipelineFlow from '../../components/PipelineFlow.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { FUNNEL_ORDER, humanize, pct, score } from '../../utils/format.js';
import { Badge, Card, Empty, ErrorBox, PageHeader, Stat } from '../../components/ui.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';
import { Donut, Funnel, decisionDonutData } from '../../components/Charts.jsx';

function Bars({ entries, tone = 'accent', raw = false }) {
  const max = Math.max(1, ...entries.map(([, v]) => v));
  return (
    <div className="bars">
      {entries.map(([k, v]) => (
        <div className="bar-row" key={k}>
          <span className="bar-label">{raw ? k : humanize(k)}</span>
          <div className="bar-track"><div className={`bar-fill fill-${typeof tone === 'function' ? tone(k) : tone}`} style={{ width: `${(v / max) * 100}%` }} /></div>
          <span className="bar-value">{v}</span>
        </div>
      ))}
    </div>
  );
}


export default function Analytics() {
  const [insights, setInsights] = useState(true);
  const { data: d, error, loading, reload } = useLoad(() => analyticsApi.dashboard(insights), [insights]);

  return (
    <>
      <PageHeader title="Analytics" eyebrow="Analytics Agent" subtitle="📊 Funnel, scores, skill gaps and agent health, with insights written by the Analytics Agent."
        actions={<>
          <label className="check inline"><input type="checkbox" checked={insights} onChange={e => setInsights(e.target.checked)} /> AI insights</label>
          <button className="btn" onClick={() => reload()} disabled={loading}>Refresh</button>
                  </>} />
      <ErrorBox error={error} onRetry={reload} />
      {loading && !d ? <SkeletonPage /> : d && (
        d.totals.jobs === 0 ? (
          <Empty title="Nothing to show yet"><Link to="/jobs/new">Create a job</Link> to start your pipeline.</Empty>
        ) : (
          <div className="stack">
            <div className="stats">
              <Stat label="Jobs" value={d.totals.jobs} hint={`${d.totals.publishedJobs} published`} icon="briefcase" tone="indigo" />
              <Stat label="Applications" value={d.totals.applications} hint="across all jobs" icon="users" tone="sky" />
              <Stat label="Shortlisted" value={d.totals.shortlisted} hint={`${pct(d.shortlistRate)} rate`} icon="target" tone="violet" />
              <Stat label="Interviews done" value={d.totals.interviewsCompleted} hint={`${pct(d.interviewCompletionRate)} completion`} icon="mic" tone="pink" />
              <Stat label="Recommended hires" value={d.totals.recommendedHires} hint="Hire or Strong hire" icon="sparkles" tone="amber" />
              <Stat label="Hired" value={d.totals.hired} hint="final decisions" icon="trophy" tone="green" />
              <Stat label="Avg match" value={d.avgMatchScore == null ? '–' : Math.round(d.avgMatchScore)} hint="Matching Agent, 0-100" icon="target" tone="sky" />
              <Stat label="Avg interview" value={d.avgInterviewScore == null ? '–' : Math.round(d.avgInterviewScore)} hint="Evaluation Agent, 0-100" icon="clipboard" tone="violet" />
            </div>

            {d.insights?.length > 0 && (
              <Card title="Analytics Agent insights" icon="sparkles" className="card-accent">
                <ul className="bullets">{d.insights.map((s, i) => <li key={i}>{s}</li>)}</ul>
              </Card>
            )}

            <div className="layout-split chart-row">
              <Card title="Hiring funnel" icon="chart" actions={<span className="muted small">% = conversion from the previous step</span>}>
                <Funnel stages={d.pipeline.filter(p => !['jobs', 'published'].includes(p.key))} />
              </Card>
              <Card title="AI recommendations" icon="sparkles">
                <Donut data={decisionDonutData(d.decisions)} centerLabel="decisions" />
              </Card>
            </div>

            <div className="layout-even">
              <Card title="Where applications are now" icon="inbox">
                <Bars entries={FUNNEL_ORDER.map(k => [k, d.funnel?.[k] ?? 0])}
                  tone={k => (k === 'REJECTED' ? 'bad' : k === 'HIRED' ? 'good' : 'accent')} />
              </Card>
              <Card title="Top skill gaps" icon="target" actions={<span className="muted small">candidates missing each required skill</span>}>
                {!d.topSkillGaps?.length ? <p className="muted">No gaps detected yet.</p> : (
                  <Bars entries={d.topSkillGaps.map(g => [g.skill, g.candidatesMissing])} tone="warn" raw />
                )}
              </Card>
            </div>

            <Card title="End-to-end flow" className="flow-card flow-card-wide">
              <PipelineFlow stages={d.pipeline} />
            </Card>

            <Card title="Jobs" className="table-card">
              <table className="table">
                <thead><tr><th>Job</th><th>Status</th><th className="num">Applicants</th><th className="num">Shortlisted</th><th className="num">Avg match</th><th className="hide-sm">Top candidates</th></tr></thead>
                <tbody>
                  {d.jobs.map(j => (
                    <tr key={j.jobId}>
                      <td><Link className="strong" to={`/jobs/${j.jobId}`}>{j.title}</Link></td>
                      <td><Badge value={j.status} /></td>
                      <td className="num">{j.applications}</td>
                      <td className="num">{j.shortlisted}</td>
                      <td className="num">{score(j.avgMatchScore)}</td>
                      <td className="hide-sm">
                        {!j.topCandidates?.length ? <span className="muted">–</span> : (
                          <div className="chips">
                            {j.topCandidates.slice(0, 3).map(c => (
                              <Link key={c.applicationId} to={`/applications/${c.applicationId}`} className="chip chip-link">
                                {c.name} · {score(c.interviewScore ?? c.matchScore)}
                              </Link>
                            ))}
                          </div>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </Card>

            <Card title="Agent performance" className="table-card">
              <table className="table">
                <thead><tr><th>Agent</th><th className="num">Runs</th><th className="num">Fallback</th><th className="num">Failed</th><th className="num">Avg latency</th></tr></thead>
                <tbody>
                  {d.agents.map(ag => (
                    <tr key={ag.agent}>
                      <td className="strong">{humanize(ag.agent)}</td>
                      <td className="num">{ag.runs}</td>
                      <td className="num">{ag.fallbackRuns > 0 ? <span className="badge badge-warn">{ag.fallbackRuns}</span> : 0}</td>
                      <td className="num">{ag.failedRuns > 0 ? <span className="badge badge-bad">{ag.failedRuns}</span> : 0}</td>
                      <td className="num">{ag.avgLatencyMs != null ? `${Math.round(ag.avgLatencyMs)} ms` : '–'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
              {d.agents.some(a => a.fallbackRuns > 0) && (
                <p className="muted small pad">Fallback runs use the built-in heuristics. Set ANTHROPIC_API_KEY on the backend to use Claude for every step.</p>
              )}
            </Card>
          </div>
        )
      )}
    </>
  );
}
