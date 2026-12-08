import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { candidatesApi } from '../../api/index.js';
import { useLoad } from '../../hooks/useLoad.js';
import { date, score } from '../../utils/format.js';
import { Badge, Empty, ErrorBox, PageHeader, Person } from '../../components/ui.jsx';
import { SkeletonTable } from '../../components/Skeleton.jsx';

export default function CandidateList() {
  const { data, error, loading, reload } = useLoad(candidatesApi.list, [], { interval: 10000 });
  const [query, setQuery] = useState('');

  const rows = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return data ?? [];
    return (data ?? []).filter(c => [c.name, c.email, c.headline, c.latestJobTitle, ...(c.skills ?? [])]
      .filter(Boolean).some(s => s.toLowerCase().includes(q)));
  }, [data, query]);

  return (
    <>
      <PageHeader title="Candidates" eyebrow="Talent pool" subtitle="Everyone who applied to your jobs. Profiles are kept up to date by the Resume Agent." />
      <input className="search" placeholder="Search by name, skill, title or job…" value={query} onChange={e => setQuery(e.target.value)} />
      <ErrorBox error={error} onRetry={reload} />
      {loading ? <SkeletonTable rows={6} cols={5} /> : !rows.length ? (
        <Empty title={query ? 'No candidates match' : 'No candidates yet'} icon="users">
          {!query && 'Candidates appear here as soon as they apply to one of your published jobs.'}
        </Empty>
      ) : (
        <div className="card table-card">
          <table className="table">
            <thead>
              <tr><th>Candidate</th><th className="hide-sm">Experience</th><th className="hide-sm">Top skills</th><th>Latest application</th><th className="num">Best match</th></tr>
            </thead>
            <tbody>
              {rows.map(c => (
                <tr key={c.candidateId}>
                  <td>
                    <Person name={c.name} to={`/candidates/${c.candidateId}`} sub={c.headline || c.email} />
                  </td>
                  <td className="hide-sm">{c.totalExperienceYears ? `${c.totalExperienceYears} yrs` : '–'}</td>
                  <td className="hide-sm">
                    <div className="chips">{(c.skills ?? []).slice(0, 4).map(s => <span key={s} className="chip">{s}</span>)}</div>
                  </td>
                  <td>
                    <Link to={`/applications/${c.latestApplicationId}`}>{c.latestJobTitle}</Link>
                    <div className="row gap-sm"><Badge value={c.latestStatus} /><span className="muted small">{date(c.lastAppliedAt)}</span></div>
                    {c.applications > 1 && <div className="muted small">+{c.applications - 1} more</div>}
                  </td>
                  <td className="num strong">{score(c.bestMatchScore)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
