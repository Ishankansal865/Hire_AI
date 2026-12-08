import { Link } from 'react-router-dom';
import { interviewsApi } from '../../api/index.js';
import { isRecruiter, useAuth } from '../../context/AuthContext.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { dateTime, score } from '../../utils/format.js';
import { Badge, Empty, ErrorBox, PageHeader, Person } from '../../components/ui.jsx';
import { SkeletonTable } from '../../components/Skeleton.jsx';

export default function InterviewList() {
  const { user } = useAuth();
  const recruiter = isRecruiter(user);
  const { data, error, loading, reload } = useLoad(recruiter ? interviewsApi.forRecruiter : interviewsApi.mine, [recruiter],
    { interval: 6000 });

  return (
    <>
      <PageHeader title="AI Interview" eyebrow="Interview Agent"
        subtitle={recruiter
          ? '🎤 Shortlisted candidates take a real-time interview. The Interview Agent adapts each question to their previous answers.'
          : '🎤 When you are shortlisted, your AI interview appears here. Answer one question at a time; there is no timer.'} />
      <ErrorBox error={error} onRetry={reload} />
      {loading ? <SkeletonTable rows={4} cols={6} /> : !data?.length ? (
        <Empty title="No interviews yet" icon="mic">
          {recruiter ? 'Interviews are scheduled automatically when a candidate is shortlisted.'
            : <>Apply to jobs from the <Link to="/jobs">job board</Link>. Shortlisted candidates are invited here.</>}
        </Empty>
      ) : (
        <div className="card table-card">
          <table className="table">
            <thead>
              <tr>
                {recruiter && <th>Candidate</th>}<th>Job</th><th>Status</th><th className="num">Answered</th>
                <th className="hide-sm">Started</th><th className="num">Score</th><th />
              </tr>
            </thead>
            <tbody>
              {data.map(i => (
                <tr key={i.interviewId}>
                  {recruiter && <td><Person name={i.candidateName} to={`/applications/${i.applicationId}`} /></td>}
                  <td>{i.jobTitle}</td>
                  <td><Badge value={i.status} /></td>
                  <td className="num">{i.answered}/{i.totalQuestions}</td>
                  <td className="hide-sm muted">{dateTime(i.startedAt)}</td>
                  <td className="num strong">{recruiter ? score(i.overallScore) : (i.status === 'COMPLETED' ? '✓' : '–')}</td>
                  <td className="num">
                    {recruiter ? (
                      <div className="row gap-sm end">
                        {i.answered > 0 && <Link className="btn btn-sm" to={`/interviews/${i.interviewId}/transcript`}>Transcript</Link>}
                        {i.evaluationId && <Link className="btn btn-sm" to={`/evaluations/${i.evaluationId}`}>Report</Link>}
                      </div>
                    ) : ['SCHEDULED', 'IN_PROGRESS'].includes(i.status) && (
                      <Link className="btn btn-primary btn-sm" to={`/interviews/${i.interviewId}/room`}>
                        {i.status === 'IN_PROGRESS' ? 'Resume' : 'Start'}
                      </Link>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
