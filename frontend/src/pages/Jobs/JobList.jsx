import { Link } from 'react-router-dom';
import { jobsApi } from '../../api/index.js';
import { useLoad } from '../../hooks/useLoad.js';
import { date, humanize } from '../../utils/format.js';
import { Badge, Empty, ErrorBox, PageHeader } from '../../components/ui.jsx';
import { SkeletonTable } from '../../components/Skeleton.jsx';

export default function RecruiterJobs() {
  const { data, error, loading, reload } = useLoad(jobsApi.mine, [], {
    interval: 3000,
    shouldPoll: jobs => jobs.some(j => j.status === 'PROCESSING'),
  });

  return (
    <>
      <PageHeader title="Jobs" eyebrow="Job Agent" subtitle="👨‍💼 Create a job → 🤖 the Job Agent rewrites it, extracts skills and screening questions → it's published."
        actions={<Link to="/jobs/new" className="btn btn-primary">+ Create job</Link>} />
      <ErrorBox error={error} onRetry={reload} />
      {loading ? <SkeletonTable rows={4} cols={6} /> : !data?.length ? (
        <Empty title="No jobs yet">
          <Link to="/jobs/new">Create your first job</Link> and the Job Agent will polish the description for you.
        </Empty>
      ) : (
        <div className="card table-card">
          <table className="table">
            <thead>
              <tr><th>Title</th><th>Status</th><th className="hide-sm">Location</th><th className="hide-sm">Type</th><th className="hide-sm">Threshold</th><th>Created</th></tr>
            </thead>
            <tbody>
              {data.map(j => (
                <tr key={j.id}>
                  <td><Link to={`/jobs/${j.id}`} className="strong">{j.title}</Link>
                    {j.biasFlags?.length > 0 && <span className="badge badge-warn ml">{j.biasFlags.length} wording flag{j.biasFlags.length > 1 ? 's' : ''}</span>}
                  </td>
                  <td><Badge value={j.status} />{j.status === 'PROCESSING' && <span className="spinner spinner-inline ml" />}</td>
                  <td className="hide-sm">{j.location || '–'}</td>
                  <td className="hide-sm">{j.employmentType ? humanize(j.employmentType) : '–'}</td>
                  <td className="hide-sm">{j.shortlistThreshold}</td>
                  <td>{date(j.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
