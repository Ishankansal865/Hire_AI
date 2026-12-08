import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { jobsApi } from '../../api/index.js';
import { useAuth } from '../../context/AuthContext.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { date, experience, humanize } from '../../utils/format.js';
import { Empty, ErrorBox } from '../../components/ui.jsx';
import { SkeletonCards } from '../../components/Skeleton.jsx';
import Icon from '../../components/Icon.jsx';

const LOGO_GRADIENTS = ['#2563eb,#0ea5e9', '#0ea5e9,#2563eb', '#38bdf8,#f97316', '#10b981,#0ea5e9', '#f59e0b,#ef4444', '#0284c7,#38bdf8'];

function JobLogo({ name, seed }) {
  const n = name || 'Job';
  const g = LOGO_GRADIENTS[[...(seed || n)].reduce((h, c) => (h * 31 + c.charCodeAt(0)) >>> 0, 0) % LOGO_GRADIENTS.length];
  return <span className="job-logo" style={{ background: `linear-gradient(135deg, ${g})` }}>{n.trim()[0]?.toUpperCase()}</span>;
}

export default function JobBoard() {
  const { user } = useAuth();
  const [page, setPage] = useState(0);
  const [query, setQuery] = useState('');
  const { data, error, loading, reload } = useLoad(() => jobsApi.publicList(page, 12), [page]);

  const jobs = data?.content ?? [];
  const totalPages = data?.totalPages ?? 1;

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return jobs;
    return jobs.filter(j => [j.title, j.company, j.department, j.location, ...(j.requiredSkills ?? [])]
      .filter(Boolean).some(s => s.toLowerCase().includes(q)));
  }, [jobs, query]);

  return (
    <>
      <section className="hero">
        <div className="hero-orb" />
        <span className="eyebrow" style={{ color: '#a5f3fc', background: 'none', WebkitTextFillColor: '#a5f3fc' }}>
          {data ? `${data.totalElements} open role${data.totalElements === 1 ? '' : 's'}` : 'Open roles'}
        </span>
        <h1>Find a role where you'll do your best work.</h1>
        <p>Apply once with your resume. Our AI agents review every application the same fair way, and if you're a fit you'll be invited to a short AI interview.</p>
        <input className="search" placeholder="Search by title, skill, company or location…" value={query} onChange={e => setQuery(e.target.value)} />
        <div className="hero-badges">
          <span>📄 Instant resume analysis</span><span>🎯 Fair, explainable matching</span><span>🎤 Interview on your schedule</span>
          {!user && <Link to="/register" style={{ color: '#fff', fontWeight: 600 }}>Create a free account →</Link>}
        </div>
      </section>

      <ErrorBox error={error} onRetry={reload} />
      {loading ? <SkeletonCards count={6} /> : error ? null : filtered.length === 0 ? (
        <Empty title={query ? 'No jobs match that search' : 'No open jobs yet'} icon="briefcase">
          {!query && 'Check back soon, or sign up as a recruiter to post one.'}
        </Empty>
      ) : (
        <div className="grid grid-cards">
          {filtered.map(job => (
            <Link key={job.id} to={`/jobs/${job.id}`} className="card job-card">
              <div className="job-card-top">
                <div className="row gap-sm" style={{ gap: 12, minWidth: 0 }}>
                  <JobLogo name={job.company || job.title} seed={job.title} />
                  <div style={{ minWidth: 0 }}>
                    <h3>{job.title}</h3>
                    <div className="muted small">{job.company || 'Hiring now'}</div>
                  </div>
                </div>
                {job.seniority && <span className="badge badge-accent">{humanize(job.seniority)}</span>}
              </div>
              <div className="meta">
                {job.location && <span><Icon name="pin" size={14} />{job.location}</span>}
                {job.employmentType && <span><Icon name="clock" size={14} />{humanize(job.employmentType)}</span>}
                {experience(job.experienceMin, job.experienceMax) && <span><Icon name="trophy" size={14} />{experience(job.experienceMin, job.experienceMax)}</span>}
              </div>
              {job.summary && <p className="clamp">{job.summary}</p>}
              <div className="chips">
                {(job.requiredSkills ?? []).slice(0, 5).map(s => <span className="chip" key={s}>{s}</span>)}
              </div>
              <div className="job-card-foot muted">
                <span className="strong" style={{ color: 'var(--text)' }}>{job.salaryRange || ''}</span>
                <span>Posted {date(job.publishedAt ?? job.createdAt)}</span>
              </div>
            </Link>
          ))}
        </div>
      )}
      {totalPages > 1 && (
        <div className="pager">
          <button className="btn btn-sm" disabled={page === 0} onClick={() => setPage(p => p - 1)}>Previous</button>
          <span className="muted">Page {page + 1} of {totalPages}</span>
          <button className="btn btn-sm" disabled={page + 1 >= totalPages} onClick={() => setPage(p => p + 1)}>Next</button>
        </div>
      )}
    </>
  );
}
