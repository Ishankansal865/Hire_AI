import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { applicationsApi, jobsApi } from '../../api/index.js';
import { useLoad } from '../../hooks/useLoad.js';
import { date, experience, humanize, score } from '../../utils/format.js';
import { useUi } from '../../context/UiContext.jsx';
import { SkeletonPage, SkeletonTable } from '../../components/Skeleton.jsx';
import { Badge, BulletList, Card, Chips, Empty, ErrorBox, PageHeader, Person } from '../../components/ui.jsx';

function Candidates({ jobId }) {
  const { data, error, loading, reload } = useLoad(() => applicationsApi.rankedForJob(jobId), [jobId], { interval: 5000 });
  if (loading) return <SkeletonTable rows={3} cols={6} />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;
  if (!data?.length) return <Empty title="No applicants yet">Candidates appear here, ranked by match score, as soon as they apply.</Empty>;
  return (
    <table className="table">
      <thead>
        <tr><th>#</th><th>Candidate</th><th>Status</th><th className="num">Match</th><th className="num">Interview</th><th>Recommendation</th><th className="hide-sm">Applied</th></tr>
      </thead>
      <tbody>
        {data.map(c => (
          <tr key={c.applicationId}>
            <td className="muted">{c.rank ?? '–'}</td>
            <td>
              <Person name={c.candidateName} to={`/applications/${c.applicationId}`} sub={c.email} />
            </td>
            <td><Badge value={c.status} /></td>
            <td className="num strong">{score(c.matchScore)}</td>
            <td className="num">{score(c.interviewScore)}</td>
            <td>{c.decision ? <Badge value={c.decision} /> : <span className="muted">–</span>}</td>
            <td className="hide-sm muted">{date(c.appliedAt)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

export default function RecruiterJobDetail() {
  const { id } = useParams();
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState(null);
  const { data: job, error, loading, reload, setData } = useLoad(() => jobsApi.get(id), [id], {
    interval: 2500, shouldPoll: j => j.status === 'PROCESSING',
  });

  const { toast, confirm } = useUi();
  async function act(fn, done, dialog) {
    if (dialog && !(await confirm(dialog))) return;
    setBusy(true);
    setActionError(null);
    try { setData(await fn(id)); toast.success(...done); }
    catch (e) { setActionError(e); toast.error('Action failed', e.message); } finally { setBusy(false); }
  }

  if (loading) return <SkeletonPage />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;

  const meta = [job.department, job.location, job.employmentType && humanize(job.employmentType),
    experience(job.experienceMin, job.experienceMax), job.salaryRange, job.seniority && humanize(job.seniority)].filter(Boolean).join(' · ');

  const actions = (
    <>
      <Badge value={job.status} />
      {job.status === 'PUBLISHED' && <Link className="btn" to={`/matching?job=${job.id}`}>AI Matching</Link>}
      {['REVIEW', 'CLOSED'].includes(job.status) && <button className="btn btn-primary" disabled={busy} onClick={() => act(jobsApi.publish, ['Job published', 'Candidates can now find and apply to it.'])}>Publish</button>}
      {job.status === 'PUBLISHED' && <button className="btn btn-danger" disabled={busy} onClick={() => act(jobsApi.close, ['Job closed', 'It no longer accepts applications.'], { title: 'Close this job?', message: 'It disappears from the job board and stops accepting applications. Existing candidates are kept, and you can publish it again any time.', confirmLabel: 'Close job', danger: true })}>Close job</button>}
    </>
  );

  return (
    <>
      <PageHeader title={job.title} subtitle={meta} back={{ to: '/jobs', label: 'Jobs' }} actions={actions} />
      <ErrorBox error={actionError} />

      {job.status === 'PROCESSING' && (
        <div className="alert alert-info"><span className="spinner spinner-inline" /> The Job Agent is enhancing your post. This page updates automatically.</div>
      )}
      {job.status === 'REVIEW' && (
        <div className="alert alert-warn">The Job Agent is done. Review the post below, then click Publish to make it live.</div>
      )}

      <Card title="Candidates (ranked by match)" className="table-card" actions={<span className="muted small">Shortlist threshold: {job.shortlistThreshold}</span>}>
        <Candidates jobId={job.id} />
      </Card>

      <div className="layout-split">
        <div className="stack">
          {job.summary && <Card title="AI summary"><p className="lead">{job.summary}</p></Card>}
          <Card title="Description"><p className="prewrap">{job.description}</p></Card>
          <Card title="Responsibilities"><BulletList items={job.responsibilities} empty="Not generated yet" /></Card>
        </div>
        <div className="stack">
          {job.biasFlags?.length > 0 && (
            <Card title="Inclusive wording flags" className="card-warn"><BulletList items={job.biasFlags} /></Card>
          )}
          <Card title="Skills">
            <h4>Required</h4><Chips items={job.requiredSkills} />
            <h4>Nice to have</h4><Chips items={job.niceToHaveSkills} tone="soft" />
          </Card>
          <Card title="Screening questions"><BulletList items={job.screeningQuestions} empty="Not generated yet" /></Card>
        </div>
      </div>
    </>
  );
}
