import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { applicationsApi, resumesApi, scheduleApi } from '../../api/index.js';
import { ScheduleCard, ScheduleModal, useScheduleActions } from '../../components/Schedule.jsx';
import { downloadFile } from '../../api/client.js';
import Timeline from '../../components/Timeline.jsx';
import { Radar } from '../../components/Charts.jsx';
import { useUi } from '../../context/UiContext.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { APP_IN_PROGRESS, dateTime, humanize, pct } from '../../utils/format.js';
import { Avatar, Badge, BulletList, Card, Chips, ErrorBox, PageHeader, ScoreBar, ScoreRing } from '../../components/ui.jsx';

const SCHEDULABLE = ['SHORTLISTED', 'INTERVIEWING', 'INTERVIEWED', 'EVALUATED', 'RECOMMENDED'];

export default function ApplicationDetail() {
  const { id } = useParams();
  const [busy, setBusy] = useState(null);
  const [scheduling, setScheduling] = useState(false);
  const rounds = useLoad(() => scheduleApi.forApplication(id), [id]);
  const roundActions = useScheduleActions(() => rounds.reload(true));
  const [actionError, setActionError] = useState(null);
  const { data: a, error, loading, reload, setData } = useLoad(() => applicationsApi.get(id), [id], {
    interval: 3000, shouldPoll: d => APP_IN_PROGRESS.includes(d.status),
  });

  const { toast, confirm } = useUi();
  const DONE = {
    shortlist: ['Shortlisted', 'The candidate has been invited to the AI interview.'],
    reprocess: ['Pipeline restarted', 'The Resume Agent is re-reading the resume.'],
    reject: ['Candidate rejected', null],
    hire: ['Hired! 🎉', 'Great decision. The application is marked as hired.'],
  };

  async function act(action, dialog) {
    if (dialog && !(await confirm(dialog))) return;
    setBusy(action);
    setActionError(null);
    try {
      setData(await applicationsApi.action(id, action));
      toast.success(...DONE[action]);
    } catch (e) { setActionError(e); toast.error('Action failed', e.message); } finally { setBusy(null); }
  }

  async function downloadResume() {
    setActionError(null);
    try { await downloadFile(resumesApi.filePath(a.resumeId), a.resumeFileName || `resume-${id}`); }
    catch (e) { setActionError(e); }
  }

  if (loading) return <SkeletonPage />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;

  const final = ['HIRED', 'REJECTED'].includes(a.status);
  const { resume: r, match: m, evaluation: rep, recommendation: rec } = a;

  const actions = (
    <>
      <button className="btn" onClick={downloadResume}>Download resume</button>
      {SCHEDULABLE.includes(a.status) && <button className="btn" onClick={() => setScheduling(true)}>Schedule interview</button>}
      {!final && ['MATCHED', 'RESUME_ANALYZED'].includes(a.status) && !a.interviewId &&
        <button className="btn" disabled={!!busy} onClick={() => act('shortlist')}>{busy === 'shortlist' ? 'Shortlisting…' : 'Shortlist for interview'}</button>}
      {(a.pipelineError || ['SUBMITTED', 'RESUME_ANALYZED'].includes(a.status)) && !a.interviewId &&
        <button className="btn" disabled={!!busy} onClick={() => act('reprocess')}>{busy === 'reprocess' ? 'Retrying…' : 'Retry pipeline'}</button>}
      {!final && <button className="btn btn-danger" disabled={!!busy} onClick={() => act('reject', { title: `Reject ${a.candidateName}?`, message: 'They will see that the team decided not to move forward. You can still shortlist them again later.', confirmLabel: 'Reject', danger: true })}>Reject</button>}
      {!final && <button className="btn btn-primary" disabled={!!busy} onClick={() => act('hire', { title: `Hire ${a.candidateName}?`, message: rec ? `The AI recommendation is ${rec.decision.replace('_', ' ').toLowerCase()} (composite ${Math.round(rec.compositeScore)}). This is your final decision.` : 'This is your final decision.', confirmLabel: 'Hire', icon: 'trophy' })}>Hire</button>}
    </>
  );

  return (
    <>
      <PageHeader
        title={<span className="row" style={{ gap: 14 }}><Avatar name={a.candidateName || r?.candidateName || 'Candidate'} size={48} />{a.candidateName || r?.candidateName || 'Candidate'}</span>}
        subtitle={<><Link to={`/candidates/${a.candidateId}`}>{a.candidateEmail}</Link> · applied to <Link to={`/jobs/${a.jobId}`}>{a.jobTitle}</Link> · {dateTime(a.appliedAt)}{a.rankInJob ? ` · rank #${a.rankInJob}` : ''}</>}
        back={{ to: `/jobs/${a.jobId}`, label: a.jobTitle }}
        actions={actions}
      />
      <div className="row gap-sm wrap status-row">
        <Badge value={a.status} />
        {a.interviewStatus && <span className="muted small">Interview: {humanize(a.interviewStatus)}</span>}
        {APP_IN_PROGRESS.includes(a.status) && <span className="muted small"><span className="spinner spinner-inline" /> Agents working… updates automatically</span>}
      </div>
      <ErrorBox error={actionError} />
      {a.pipelineError && <div className="alert alert-bad">Pipeline error: {a.pipelineError}</div>}

      <Card title="Pipeline" className="timeline-card">
        <Timeline steps={a.timeline} />
      </Card>

      {rec && (
        <Card className={`card-decision decision-${rec.decision}`}>
          <div className="decision">
            <ScoreRing value={rec.compositeScore} label="Composite" />
            <div className="grow">
              <div className="row gap-sm wrap">
                <span className="eyebrow">🧑‍💼 AI recommendation</span>
                <Badge value={rec.decision} />
                <span className="muted small">Confidence {pct(rec.confidence)}</span>
              </div>
              <p className="lead">{rec.reasoning}</p>
              <div className="two-col">
                <div><h4>Risks</h4><BulletList items={rec.risks} /></div>
                <div><h4>Next steps</h4><BulletList items={rec.nextSteps} /></div>
              </div>
              <p className="muted small">Composite = 35% match + 65% interview. The final hiring decision is always yours.</p>
            </div>
          </div>
        </Card>
      )}

      {(rounds.data?.length > 0 || SCHEDULABLE.includes(a.status)) && (
        <Card title="📅 Interview rounds" actions={SCHEDULABLE.includes(a.status) && <button className="btn btn-sm btn-primary" onClick={() => setScheduling(true)}>Schedule interview</button>}>
          {!rounds.data?.length ? (
            <p className="muted">No human interview rounds yet. Schedule a technical, HR, managerial or final round; {a.candidateName || 'the candidate'} gets an e-mail with a calendar invite.</p>
          ) : (
            <div className="stack-sm">
              {rounds.data.map(s => <ScheduleCard key={s.id} s={s} role="recruiter" compact onAction={roundActions.open} />)}
            </div>
          )}
        </Card>
      )}
      {scheduling && <ScheduleModal application={{ applicationId: a.applicationId ?? a.id, candidateName: a.candidateName, jobTitle: a.jobTitle }}
        onClose={() => setScheduling(false)} onSaved={() => rounds.reload(true)} />}
      {roundActions.dialogs}

      <div className="layout-even">
        <Card title="🎯 Resume match" actions={<Link className="btn btn-sm" to={`/matching?job=${a.jobId}`}>Ranking</Link>}>
          {!m ? <p className="muted">Waiting for the Matching agent…</p> : (
            <div className="stack">
              <div className="row gap center-y">
                <ScoreRing value={m.overallScore} label="Match" />
                <div className="grow stack-sm">
                  <ScoreBar label="Skills" weight="55%" value={m.skillScore} />
                  <ScoreBar label="Experience" weight="25%" value={m.experienceScore} />
                  <ScoreBar label="Semantic fit" weight="20%" value={m.semanticScore} />
                </div>
              </div>
              {m.rationale && <p>{m.rationale}</p>}
              <h4>Matched skills</h4><Chips items={m.matchedSkills} tone="good" />
              <h4>Missing skills</h4><Chips items={m.missingSkills} tone="bad" />
              <p className="muted small">Shortlist threshold for this job: {a.shortlistThreshold}</p>
            </div>
          )}
        </Card>

        <Card title="🧪 Interview report" actions={a.evaluationId && <Link className="btn btn-sm" to={`/evaluations/${a.evaluationId}`}>Full report</Link>}>
          {!rep ? (
            <p className="muted">{a.interviewId ? 'Available once the candidate finishes the interview and the Evaluation agent scores it.' : 'Candidate has not been invited to an interview.'}</p>
          ) : (
            <div className="stack">
              <div className="radar-wrap">
                <Radar size={230} axes={[
                  { label: 'Technical', value: rep.technicalScore, weight: '40%' },
                  { label: 'Problem solving', value: rep.problemSolvingScore, weight: '25%' },
                  { label: 'Communication', value: rep.communicationScore, weight: '20%' },
                  { label: 'Culture fit', value: rep.cultureFitScore, weight: '15%' },
                ]} />
                <ScoreRing value={rep.overallScore} label="Interview" />
              </div>
              {rep.summary && <p>{rep.summary}</p>}
              <div className="two-col">
                <div><h4>Strengths</h4><BulletList items={rep.strengths} /></div>
                <div><h4>Weaknesses</h4><BulletList items={rep.weaknesses} /></div>
              </div>
            </div>
          )}
        </Card>
      </div>

      <Card title="📄 Resume analysis" actions={a.resumeId && r && <Link className="btn btn-sm" to={`/resumes/${a.resumeId}`}>Open</Link>}>
        {!r ? <p className="muted">Waiting for the Resume agent…</p> : (
          <div className="stack">
            <div className="facts">
              <div><span className="muted small">Current title</span><strong>{r.currentTitle || '–'}</strong></div>
              <div><span className="muted small">Experience</span><strong>{r.totalExperienceYears != null ? `${Number(r.totalExperienceYears).toFixed(1).replace(/\.0$/, '')} yrs` : '–'}</strong></div>
              <div><span className="muted small">Phone</span><strong>{r.phone || '–'}</strong></div>
              <div><span className="muted small">File</span><strong className="truncate">{a.resumeFileName || '–'}</strong></div>
            </div>
            {r.summary && <p>{r.summary}</p>}
            <h4>Skills</h4><Chips items={r.skills} />
            <div className="two-col">
              <div><h4>Experience</h4><BulletList items={r.experience} /></div>
              <div><h4>Education</h4><BulletList items={r.education} />
                {r.certifications?.length > 0 && <><h4>Certifications</h4><BulletList items={r.certifications} /></>}</div>
            </div>
            <div className="two-col">
              <div><h4>Strengths</h4><BulletList items={r.strengths} /></div>
              <div><h4>Red flags</h4><BulletList items={r.redFlags} /></div>
            </div>
          </div>
        )}
      </Card>

      {a.coverLetter && <Card title="Cover letter"><p className="prewrap">{a.coverLetter}</p></Card>}
      {a.interviewId && (
        <Card title="🎤 AI interview" actions={<Link className="btn btn-sm" to={`/interviews/${a.interviewId}/transcript`}>View transcript</Link>}>
          <p className="muted">Status: {humanize(a.interviewStatus)}</p>
        </Card>
      )}
    </>
  );
}
