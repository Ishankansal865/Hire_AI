import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { applicationsApi, jobsApi, matchingApi } from '../../api/index.js';
import { useLoad } from '../../hooks/useLoad.js';
import { score } from '../../utils/format.js';
import { Badge, Empty, ErrorBox, PageHeader, Person } from '../../components/ui.jsx';
import { MatchBreakdown } from '../../components/AnalysisViews.jsx';
import { useUi } from '../../context/UiContext.jsx';
import { SkeletonTable } from '../../components/Skeleton.jsx';

function MiniBar({ value, threshold }) {
  const v = value == null ? 0 : Math.max(0, Math.min(100, value));
  const tone = threshold != null ? (v >= threshold ? 'good' : 'warn') : v >= 70 ? 'good' : v >= 55 ? 'warn' : 'bad';
  return (
    <div className="minibar">
      <div className="scorebar-track">
        <div className={`scorebar-fill fill-${tone}`} style={{ width: `${v}%` }} />
        {threshold != null && <span className="threshold-mark" style={{ left: `${threshold}%` }} />}
      </div>
      <strong>{score(value)}</strong>
    </div>
  );
}

function Board({ jobId }) {
  const { data: b, error, loading, reload } = useLoad(() => matchingApi.board(jobId), [jobId], { interval: 6000 });
  const [open, setOpen] = useState(null);
  const [busy, setBusy] = useState(null);
  const [actionError, setActionError] = useState(null);

  const { toast, confirm } = useUi();
  async function shortlist(applicationId, name) {
    const ok = await confirm({ title: `Shortlist ${name}?`, message: 'They are below the automatic threshold. Shortlisting invites them to the AI interview.', confirmLabel: 'Shortlist', icon: 'target' });
    if (!ok) return;
    setBusy(applicationId); setActionError(null);
    try { await applicationsApi.action(applicationId, 'shortlist'); await reload(true); toast.success(`${name} shortlisted`, 'An AI interview has been scheduled.'); }
    catch (e) { setActionError(e); toast.error('Could not shortlist', e.message); }
    finally { setBusy(null); }
  }


  if (loading) return <SkeletonTable rows={4} cols={7} />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;
  const skills = b.requiredSkills ?? [];

  return (
    <div className="stack">
      <div className="card match-head">
        <div>
          <h2>{b.jobTitle}</h2>
          <p className="muted small">
            {b.applicants} applicant{b.applicants === 1 ? '' : 's'}{b.pending > 0 && ` · ${b.pending} still being analysed`} ·
            score = skills 55% + experience 25% + semantic fit 20% · auto-shortlist at <strong>{b.shortlistThreshold}</strong>
          </p>
        </div>
        <Link className="btn btn-sm" to={`/jobs/${b.jobId}`}>Job details</Link>
      </div>
      <ErrorBox error={actionError} />
      {!b.rows.length ? <Empty title="No applicants yet">Rankings appear as soon as candidates apply.</Empty> : (
        <div className="card table-card">
          <table className="table match-table">
            <thead>
              <tr>
                <th>#</th><th>Candidate</th><th className="col-score">Match</th>
                <th className="num hide-sm">Skills</th><th className="num hide-sm">Exp.</th><th className="num hide-sm">Semantic</th>
                {skills.map(s => <th key={s} className="skill-col hide-md" title={s}><span>{s}</span></th>)}
                <th />
              </tr>
            </thead>
            <tbody>
              {b.rows.map(r => {
                const m = r.match;
                const isOpen = open === r.applicationId;
                return [
                  <tr key={r.applicationId} className={`${r.aboveThreshold ? 'row-above' : ''} clickable`} onClick={() => m && setOpen(isOpen ? null : r.applicationId)}>
                    <td className="muted">{r.rank ?? '–'}</td>
                    <td>
                      <div onClick={e => e.stopPropagation()}>
                        <Person name={r.candidateName} to={`/applications/${r.applicationId}`} sub={<Badge value={r.status} />} />
                      </div>
                    </td>
                    <td className="col-score">{m ? <MiniBar value={m.overallScore} threshold={b.shortlistThreshold} /> : <span className="muted small"><span className="spinner spinner-inline" /> analysing</span>}</td>
                    <td className="num hide-sm">{m ? score(m.skillScore) : '–'}</td>
                    <td className="num hide-sm">{m ? score(m.experienceScore) : '–'}</td>
                    <td className="num hide-sm">{m ? score(m.semanticScore) : '–'}</td>
                    {skills.map(s => (
                      <td key={s} className="skill-col hide-md">
                        {!m ? '' : m.matchedSkills.includes(s) ? <span className="dot-yes" title={`Has ${s}`}>●</span> : <span className="dot-no" title={`Missing ${s}`}>○</span>}
                      </td>
                    ))}
                    <td className="num">
                      {m && !r.aboveThreshold && ['MATCHED', 'RESUME_ANALYZED'].includes(r.status) && (
                        <button className="btn btn-sm" disabled={busy === r.applicationId}
                          onClick={e => { e.stopPropagation(); shortlist(r.applicationId, r.candidateName); }}>
                          {busy === r.applicationId ? '…' : 'Shortlist'}
                        </button>
                      )}
                    </td>
                  </tr>,
                  isOpen && (
                    <tr key={`${r.applicationId}-x`} className="row-expand">
                      <td colSpan={7 + skills.length}><MatchBreakdown match={m} threshold={b.shortlistThreshold} /></td>
                    </tr>
                  ),
                ];
              })}
            </tbody>
          </table>
          <p className="muted small pad">Click a row for the Matching Agent's rationale. ● has the skill · ○ missing. Shortlisting invites the candidate to the AI interview.</p>
        </div>
      )}
    </div>
  );
}

export default function AIMatching() {
  const [params, setParams] = useSearchParams();
  const { data: jobs, error, loading } = useLoad(jobsApi.mine, []);
  const usable = (jobs ?? []).filter(j => j.status !== 'PROCESSING');
  const jobId = params.get('job');

  useEffect(() => {
    if (!jobId && usable.length) setParams({ job: String(usable[0].id) }, { replace: true });
  }, [jobId, usable.length]); // eslint-disable-line react-hooks/exhaustive-deps

  return (
    <>
      <PageHeader title="AI Matching" eyebrow="Matching Agent" subtitle="🎯 The Matching Agent scores every applicant against the job and ranks them."
        actions={usable.length > 0 && (
          <select className="search select-inline" value={jobId ?? ''} onChange={e => setParams({ job: e.target.value })}>
            {usable.map(j => <option key={j.id} value={j.id}>{j.title}</option>)}
          </select>
        )} />
      <ErrorBox error={error} />
      {loading ? <SkeletonTable rows={4} cols={7} /> : !usable.length ? (
        <Empty title="No jobs to match against yet"><Link to="/jobs/new">Create a job</Link> first.</Empty>
      ) : jobId && <Board jobId={jobId} />}
    </>
  );
}
