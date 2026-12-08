import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { applicationsApi, jobsApi } from '../../api/index.js';
import { isCandidate, isRecruiter, useAuth } from '../../context/AuthContext.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { experience, humanize } from '../../utils/format.js';
import { useUi } from '../../context/UiContext.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';
import { BulletList, Card, Chips, ErrorBox, PageHeader } from '../../components/ui.jsx';

const ACCEPT = '.pdf,.doc,.docx,.txt,.rtf,.odt';

function ApplyForm({ jobId }) {
  const navigate = useNavigate();
  const { toast } = useUi();
  const [file, setFile] = useState(null);
  const [coverLetter, setCoverLetter] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  async function submit(e) {
    e.preventDefault();
    if (!file) return setError(new Error('Please choose a resume file.'));
    setBusy(true);
    setError(null);
    try {
      await applicationsApi.apply(jobId, file, coverLetter.trim());
      toast.success('Application sent', 'The Resume Agent is reading your resume now.');
      navigate('/my/applications', { state: { applied: true } });
    } catch (err) {
      setError(err);
      setBusy(false);
    }
  }

  return (
    <form onSubmit={submit} className="stack">
      <ErrorBox error={error} />
      <label className="dropzone">
        <input type="file" accept={ACCEPT} onChange={e => setFile(e.target.files?.[0] ?? null)} />
        {file ? <><strong>{file.name}</strong><span className="muted">{(file.size / 1024).toFixed(0)} KB · click to change</span></>
          : <><strong>Upload your resume</strong><span className="muted">PDF, DOCX, DOC, TXT, RTF or ODT</span></>}
      </label>
      <label className="field">
        <span>Cover letter <span className="muted">(optional)</span></span>
        <textarea rows={5} value={coverLetter} onChange={e => setCoverLetter(e.target.value)}
          placeholder="Why are you a good fit for this role?" />
      </label>
      <button className="btn btn-primary btn-block" disabled={busy}>{busy ? 'Submitting…' : 'Submit application'}</button>
      <p className="muted small">📄 The Resume Agent reads your resume and 🎯 the Matching Agent scores it against this job. If you're shortlisted, you'll be invited to a short 🎤 AI interview. Want a preview first? Try the <Link to={`/resume-analyzer?job=${jobId}`}>Resume Analyzer</Link>.</p>
    </form>
  );
}

export default function JobDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const { data: job, error, loading, reload } = useLoad(() => jobsApi.publicGet(id), [id]);

  if (loading) return <SkeletonPage />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;

  const meta = [job.company, job.department, job.location, job.employmentType && humanize(job.employmentType),
    experience(job.experienceMin, job.experienceMax), job.salaryRange].filter(Boolean).join(' · ');

  return (
    <>
      <PageHeader title={job.title} subtitle={meta} back={{ to: '/jobs', label: 'All jobs' }} />
      <div className="layout-split">
        <div className="stack">
          {job.summary && <Card><p className="lead">{job.summary}</p></Card>}
          <Card title="About the role"><p className="prewrap">{job.description}</p></Card>
          {job.responsibilities?.length > 0 && <Card title="Responsibilities"><BulletList items={job.responsibilities} /></Card>}
          <Card title="Skills">
            <h4>Required</h4>
            <Chips items={job.requiredSkills} />
            {job.niceToHaveSkills?.length > 0 && <><h4>Nice to have</h4><Chips items={job.niceToHaveSkills} tone="soft" /></>}
          </Card>
        </div>
        <aside className="stack sticky">
          <Card title="Apply">
            {isCandidate(user) ? <ApplyForm jobId={job.id} />
              : isRecruiter(user) ? <p className="muted">You're signed in as a recruiter. Sign in with a candidate account to apply.</p>
                : (
                  <div className="stack">
                    <p className="muted">Sign in as a candidate to apply.</p>
                    <Link to="/login" state={{ from: `/jobs/${job.id}` }} className="btn btn-primary btn-block">Log in</Link>
                    <Link to="/register" className="btn btn-block">Create account</Link>
                  </div>
                )}
          </Card>
          {job.screeningQuestions?.length > 0 && (
            <Card title="Things we'll ask about"><BulletList items={job.screeningQuestions} /></Card>
          )}
        </aside>
      </div>
    </>
  );
}
