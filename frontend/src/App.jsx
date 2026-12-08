import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import Layout from './components/Layout.jsx';
import CommandPalette from './components/CommandPalette.jsx';
import { SkeletonPage } from './components/Skeleton.jsx';
import { Spinner } from './components/ui.jsx';
import { isAdmin, isCandidate, isRecruiter, useAuth } from './context/AuthContext.jsx';

// Landing
import Landing from './pages/Landing/Landing.jsx';
// Login
import Login from './pages/Login/Login.jsx';
import Register from './pages/Login/Register.jsx';
// Dashboard
import Dashboard from './pages/Dashboard/Dashboard.jsx';
// Jobs
import JobList from './pages/Jobs/JobList.jsx';
import NewJob from './pages/Jobs/NewJob.jsx';
import JobDetail from './pages/Jobs/JobDetail.jsx';
import JobBoard from './pages/Jobs/JobBoard.jsx';
import PublicJob from './pages/Jobs/PublicJob.jsx';
import MyApplications from './pages/Jobs/MyApplications.jsx';
// Candidates
import CandidateList from './pages/Candidates/CandidateList.jsx';
import CandidateProfile from './pages/Candidates/CandidateProfile.jsx';
import ApplicationDetail from './pages/Candidates/ApplicationDetail.jsx';
// Resume Analyzer
import ResumeAnalyzer from './pages/ResumeAnalyzer/ResumeAnalyzer.jsx';
import ResumeDetail from './pages/ResumeAnalyzer/ResumeDetail.jsx';
// AI Matching
import AIMatching from './pages/AIMatching/AIMatching.jsx';
// AI Interview
import InterviewList from './pages/AIInterview/InterviewList.jsx';
import InterviewRoom from './pages/AIInterview/InterviewRoom.jsx';
import Transcript from './pages/AIInterview/Transcript.jsx';
// Interview Evaluation
import EvaluationList from './pages/InterviewEvaluation/EvaluationList.jsx';
import EvaluationDetail from './pages/InterviewEvaluation/EvaluationDetail.jsx';
// Analytics
import Analytics from './pages/Analytics/Analytics.jsx';
// Interview scheduling
import Schedule from './pages/Schedule/Schedule.jsx';
// Admin
import AdminOverview from './pages/Admin/AdminOverview.jsx';
import AdminUsers from './pages/Admin/AdminUsers.jsx';
import AdminSettings from './pages/Admin/AdminSettings.jsx';

function Require({ check, children }) {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <SkeletonPage />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  if (check && !check(user)) return <Navigate to="/" replace />;
  return children;
}

/** Same URL, different page per role (e.g. /jobs is "my jobs" for recruiters, the job board for everyone else). */
function ByRole({ recruiter, other }) {
  const { user, loading } = useAuth();
  if (loading) return <Spinner label="Loading…" />;
  return isRecruiter(user) ? recruiter : other;
}

function Home() {
  const { user, loading } = useAuth();
  if (loading) return <SkeletonPage />;
  if (isAdmin(user)) return <Navigate to="/admin" replace />;
  if (isRecruiter(user)) return <Navigate to="/dashboard" replace />;
  if (isCandidate(user)) return <Navigate to="/my/applications" replace />;
  return <Landing />;
}

const R = page => <Require check={isRecruiter}>{page}</Require>;
const C = page => <Require check={isCandidate}>{page}</Require>;
const Any = page => <Require>{page}</Require>;
const A = page => <Require check={isAdmin}>{page}</Require>;

export default function App() {
  return (
    <>
    <CommandPalette />
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<Home />} />
        <Route path="login" element={<Login />} />
        <Route path="register" element={<Register />} />

        <Route path="dashboard" element={R(<Dashboard />)} />

        <Route path="jobs" element={<ByRole recruiter={R(<JobList />)} other={<JobBoard />} />} />
        <Route path="jobs/new" element={R(<NewJob />)} />
        <Route path="jobs/:id" element={<ByRole recruiter={R(<JobDetail />)} other={<PublicJob />} />} />
        <Route path="my/applications" element={C(<MyApplications />)} />

        <Route path="candidates" element={R(<CandidateList />)} />
        <Route path="candidates/:id" element={R(<CandidateProfile />)} />
        <Route path="applications/:id" element={R(<ApplicationDetail />)} />

        <Route path="resume-analyzer" element={Any(<ResumeAnalyzer />)} />
        <Route path="resumes/:id" element={Any(<ResumeDetail />)} />

        <Route path="matching" element={R(<AIMatching />)} />

        <Route path="interviews" element={Any(<InterviewList />)} />
        <Route path="interviews/:id/room" element={C(<InterviewRoom />)} />
        <Route path="interviews/:id/transcript" element={R(<Transcript />)} />

        <Route path="evaluations" element={R(<EvaluationList />)} />
        <Route path="evaluations/:id" element={R(<EvaluationDetail />)} />

        <Route path="analytics" element={R(<Analytics />)} />
        <Route path="schedule" element={Any(<Schedule />)} />

        <Route path="admin" element={A(<AdminOverview />)} />
        <Route path="admin/users" element={A(<AdminUsers />)} />
        <Route path="admin/settings" element={A(<AdminSettings />)} />

        <Route path="*" element={<div className="empty"><strong>Page not found</strong></div>} />
      </Route>
    </Routes>
    </>
  );
}
