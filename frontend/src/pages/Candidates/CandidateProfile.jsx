import { Link, useParams } from 'react-router-dom';
import { candidatesApi } from '../../api/index.js';
import { useLoad } from '../../hooks/useLoad.js';
import { date, score } from '../../utils/format.js';
import { Avatar, Badge, Card, Chips, ErrorBox, PageHeader } from '../../components/ui.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';

export default function CandidateProfile() {
  const { id } = useParams();
  const { data: c, error, loading, reload } = useLoad(() => candidatesApi.get(id), [id]);

  if (loading) return <SkeletonPage />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;

  return (
    <>
      <PageHeader title={<span className="row gap" style={{ gap: 14 }}><Avatar name={c.name} size={48} />{c.name}</span>} subtitle={[c.headline, c.email, c.phone].filter(Boolean).join(' · ')}
        back={{ to: '/candidates', label: 'Candidates' }} />
      <div className="layout-split">
        <Card title={`Applications to your jobs (${c.applications.length})`} className="table-card">
          <table className="table">
            <thead><tr><th>Job</th><th>Status</th><th className="num">Match</th><th className="num">Interview</th><th>Recommendation</th><th className="hide-sm">Applied</th></tr></thead>
            <tbody>
              {c.applications.map(a => (
                <tr key={a.applicationId}>
                  <td><Link className="strong" to={`/applications/${a.applicationId}`}>Open report</Link>
                    {a.rank && <div className="muted small">rank #{a.rank}</div>}</td>
                  <td><Badge value={a.status} /></td>
                  <td className="num">{score(a.matchScore)}</td>
                  <td className="num">{score(a.interviewScore)}</td>
                  <td>{a.decision ? <Badge value={a.decision} /> : <span className="muted">–</span>}</td>
                  <td className="hide-sm muted">{date(a.appliedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
        <Card title="Profile">
          <div className="facts facts-2">
            <div><span className="muted small">Current title</span><strong>{c.headline || '–'}</strong></div>
            <div><span className="muted small">Experience</span><strong>{c.totalExperienceYears ? `${c.totalExperienceYears} yrs` : '–'}</strong></div>
          </div>
          {c.summary && <p className="pad-top">{c.summary}</p>}
          <h4>Skills</h4>
          <Chips items={c.skills} />
        </Card>
      </div>
    </>
  );
}
