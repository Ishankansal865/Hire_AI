import { Link, useLocation } from 'react-router-dom';
import { applicationsApi, scheduleApi } from '../../api/index.js';
import { ScheduleCard } from '../../components/Schedule.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { APP_IN_PROGRESS, date } from '../../utils/format.js';
import { Badge, Empty, ErrorBox, PageHeader } from '../../components/ui.jsx';
import { SkeletonCards } from '../../components/Skeleton.jsx';
import Timeline from '../../components/Timeline.jsx';

function candidateMessage(a) {
  switch (a.status) {
    case 'SUBMITTED':
    case 'RESUME_ANALYZED': return 'Our agents are reviewing your resume…';
    case 'MATCHED': return 'Thanks for applying. The recruiter will review your profile.';
    case 'SHORTLISTED': return "You've been shortlisted! Take your AI interview when you're ready.";
    case 'INTERVIEWING': return 'Your interview is in progress. You can pick up where you left off.';
    case 'INTERVIEWED':
    case 'EVALUATED': return 'Interview done. We are evaluating your answers.';
    case 'RECOMMENDED': return 'Your application is with the hiring team for a final decision.';
    case 'HIRED': return 'Congratulations, you got an offer! 🎉';
    case 'REJECTED': return 'The team decided not to move forward this time. Thank you for applying.';
    default: return '';
  }
}

export default function MyApplications() {
  const location = useLocation();
  const { data, error, loading, reload } = useLoad(applicationsApi.mine, [], {
    interval: 4000,
    shouldPoll: list => list.some(a => APP_IN_PROGRESS.includes(a.status) || a.status === 'SHORTLISTED'),
  });
  const { data: rounds } = useLoad(scheduleApi.mine, [], { interval: 30000 });
  const upcomingFor = appId => (rounds ?? []).filter(s => s.applicationId === appId && s.status === 'SCHEDULED' && new Date(s.endsAt) > new Date());

  return (
    <>
      <PageHeader title="My applications" actions={<Link to="/jobs" className="btn">Browse jobs</Link>} />
      {location.state?.applied && <div className="alert alert-good">Application submitted. The Resume Agent is reading your resume now.</div>}
      <ErrorBox error={error} onRetry={reload} />
      {loading ? <SkeletonCards count={2} /> : !data?.length ? (
        <Empty title="You haven't applied anywhere yet"><Link to="/jobs">Find a job</Link></Empty>
      ) : (
        <div className="stack">
          {data.map(a => {
            const canInterview = a.interviewId && ['SCHEDULED', 'IN_PROGRESS'].includes(a.interviewStatus);
            return (
              <div key={a.applicationId} className="card app-card">
                <div className="row between wrap gap-sm">
                  <div>
                    <Link to={`/jobs/${a.jobId}`}><h3>{a.jobTitle}</h3></Link>
                    <div className="muted small">{a.company ? `${a.company} · ` : ''}Applied {date(a.appliedAt)}</div>
                  </div>
                  <div className="row gap-sm">
                    <Badge value={a.status} />
                    {canInterview && (
                      <Link className="btn btn-primary" to={`/interviews/${a.interviewId}/room`}>
                        {a.interviewStatus === 'IN_PROGRESS' ? 'Resume interview' : 'Start AI interview'}
                      </Link>
                    )}
                  </div>
                </div>
                <Timeline steps={a.timeline} compact />
                {upcomingFor(a.applicationId).map(s => (
                  <div key={s.id} className="app-round">
                    <span className="eyebrow">📅 Upcoming interview</span>
                    <ScheduleCard s={s} role="candidate" compact />
                  </div>
                ))}
                <p className="muted">
                  {APP_IN_PROGRESS.includes(a.status) && <span className="spinner spinner-inline" />} {candidateMessage(a)}
                </p>
              </div>
            );
          })}
        </div>
      )}
    </>
  );
}
