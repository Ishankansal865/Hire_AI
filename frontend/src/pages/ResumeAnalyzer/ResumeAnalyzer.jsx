import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { jobsApi, resumesApi } from '../../api/index.js';
import { isRecruiter, useAuth } from '../../context/AuthContext.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { date, score } from '../../utils/format.js';
import { Card, Empty, ErrorBox, PageHeader, Person, Spinner } from '../../components/ui.jsx';
import { MatchBreakdown, ResumeAnalysis } from '../../components/AnalysisViews.jsx';
import { useUi } from '../../context/UiContext.jsx';
import { SkeletonTable } from '../../components/Skeleton.jsx';

const ACCEPT = '.pdf,.doc,.docx,.txt,.rtf,.odt';

/** Jobs to match against: the recruiter's own jobs, or published jobs for candidates. */
function useJobOptions(recruiter) {
  return useLoad(() => (recruiter ? jobsApi.mine() : jobsApi.publicList(0, 100).then(p => p.content)), [recruiter]);
}

function AnalyzeTool({ recruiter, initialJob }) {
  const { toast } = useUi();
  const { data: jobs } = useJobOptions(recruiter);
  const [file, setFile] = useState(null);
  const [jobId, setJobId] = useState(initialJob ?? '');
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const threshold = jobs?.find(j => String(j.id) === String(result?.jobId))?.shortlistThreshold;

  async function run(e) {
    e.preventDefault();
    if (!file) return setError(new Error('Choose a resume file first.'));
    setBusy(true); setError(null); setResult(null);
    try {
      const r = await resumesApi.analyze(file, jobId || null);
      setResult(r);
      toast.success('Analysis ready', r.match ? `Match score: ${Math.round(r.match.overallScore)}/100` : `${r.resume.skills.length} skills found`);
    }
    catch (err) { setError(err); }
    finally { setBusy(false); }
  }

  return (
    <div className="stack">
      <form className="card analyzer-form" onSubmit={run}>
        <label className="dropzone">
          <input type="file" accept={ACCEPT} onChange={e => { setFile(e.target.files?.[0] ?? null); setResult(null); }} />
          {file ? <><strong>{file.name}</strong><span className="muted">{(file.size / 1024).toFixed(0)} KB · click to change</span></>
            : <><strong>Upload a resume</strong><span className="muted">PDF, DOCX, DOC, TXT, RTF or ODT</span></>}
        </label>
        <label className="field">
          <span>Match against a job <span className="muted">(optional)</span></span>
          <select value={jobId} onChange={e => setJobId(e.target.value)}>
            <option value="">No job, just analyse the resume</option>
            {(jobs ?? []).filter(j => j.status !== 'PROCESSING').map(j => <option key={j.id} value={j.id}>{j.title}</option>)}
          </select>
        </label>
        <button className="btn btn-primary" disabled={busy}>{busy ? 'Agents working…' : 'Analyse resume'}</button>
        <p className="muted small span-all">
          {recruiter ? 'Runs the 📄 Resume Agent (and 🎯 Matching Agent if you pick a job) on any resume. Nothing is saved and no application is created.'
            : 'See how our agents read your resume before you apply. Nothing is saved and the recruiter does not see this.'}
        </p>
      </form>
      <ErrorBox error={error} />
      {busy && <Spinner label="📄 Resume Agent is reading the resume…" />}
      {result && (
        <div className={result.match ? 'layout-even' : ''}>
          <Card title="📄 Resume analysis" actions={<span className="muted small">{result.wordCount} words</span>}>
            <ResumeAnalysis resume={result.resume} />
          </Card>
          {result.match && (
            <Card title={`🎯 Match for ${result.jobTitle}`}>
              <MatchBreakdown match={result.match} threshold={threshold} />
            </Card>
          )}
        </div>
      )}
    </div>
  );
}

function AnalyzedList() {
  const { data: jobs } = useJobOptions(true);
  const [jobId, setJobId] = useState('');
  const { data, error, loading, reload } = useLoad(() => resumesApi.list(jobId || null), [jobId], { interval: 10000 });

  return (
    <div className="stack">
      <div className="row gap-sm wrap">
        <select className="search select-inline" value={jobId} onChange={e => setJobId(e.target.value)}>
          <option value="">All jobs</option>
          {(jobs ?? []).map(j => <option key={j.id} value={j.id}>{j.title}</option>)}
        </select>
      </div>
      <ErrorBox error={error} onRetry={reload} />
      {loading ? <SkeletonTable rows={4} cols={6} /> : !data?.length ? (
        <Empty title="No analysed resumes yet" icon="file">Every resume a candidate submits is analysed here by the Resume Agent.</Empty>
      ) : (
        <div className="card table-card">
          <table className="table">
            <thead><tr><th>Candidate</th><th className="hide-sm">Job</th><th className="hide-sm">Skills found</th><th className="num">Exp.</th><th className="num">Flags</th><th className="num">Match</th><th className="hide-sm">Analysed</th></tr></thead>
            <tbody>
              {data.map(r => (
                <tr key={r.resumeId}>
                  <td><Person name={r.candidateName} to={`/resumes/${r.resumeId}`} sub={r.currentTitle || r.fileName} /></td>
                  <td className="hide-sm"><Link to={`/jobs/${r.jobId}`}>{r.jobTitle}</Link></td>
                  <td className="hide-sm"><div className="chips">{r.skills.slice(0, 4).map(s => <span key={s} className="chip">{s}</span>)}
                    {r.skills.length > 4 && <span className="muted small">+{r.skills.length - 4}</span>}</div></td>
                  <td className="num">{r.totalExperienceYears ? `${r.totalExperienceYears}y` : '–'}</td>
                  <td className="num">{r.redFlagsCount > 0 ? <span className="badge badge-warn">{r.redFlagsCount}</span> : 0}</td>
                  <td className="num strong">{score(r.matchScore)}</td>
                  <td className="hide-sm muted">{date(r.analyzedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

export default function ResumeAnalyzer() {
  const { user } = useAuth();
  const recruiter = isRecruiter(user);
  const [params] = useSearchParams();
  const [tab, setTab] = useState(recruiter && !params.get('job') ? 'list' : 'tool');

  return (
    <>
      <PageHeader title="Resume Analyzer" eyebrow="Resume Agent"
        subtitle="📄 The Resume Agent turns a resume into a structured profile: skills, experience, education, strengths and red flags." />
      {recruiter && (
        <div className="tabs" role="tablist">
          <button role="tab" aria-selected={tab === 'list'} className={tab === 'list' ? 'active' : ''} onClick={() => setTab('list')}>Analysed resumes</button>
          <button role="tab" aria-selected={tab === 'tool'} className={tab === 'tool' ? 'active' : ''} onClick={() => setTab('tool')}>Analyse a resume</button>
        </div>
      )}
      {tab === 'list' && recruiter ? <AnalyzedList /> : <AnalyzeTool recruiter={recruiter} initialJob={params.get('job')} />}
    </>
  );
}
