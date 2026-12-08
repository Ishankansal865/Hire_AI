import { Link } from 'react-router-dom';

const AGENTS = [
  ['🤖', 'Job Agent'], ['📄', 'Resume Agent'], ['🎯', 'Matching Agent'], ['🎤', 'Interview Agent'],
  ['🧪', 'Evaluation Agent'], ['🧑‍💼', 'Recommendation Agent'],
];

/** Split-screen frame for Login and Register: product showcase on the left, form on the right. */
export default function AuthLayout({ children }) {
  return (
    <div className="auth-page">
      <section className="auth-showcase">
        <Link to="/jobs" className="brand" style={{ color: '#fff' }}>
          <span className="brand-mark">H</span><span className="brand-text">Hire<span className="brand-ai">AI</span></span>
        </Link>
        <div>
          <h2>Hire the right people,<br />with seven AI agents<br />doing the heavy lifting.</h2>
          <p>From the job post to the final recommendation: resumes analysed, candidates ranked, interviews run and scored, all explainable. You make the final call.</p>
        </div>
        <div className="auth-agents">
          {AGENTS.map(([icon, name], i) => (
            <div key={name} className="auth-agent" style={{ animationDelay: `${i * 60}ms` }}><span>{icon}</span><span>{name}</span></div>
          ))}
        </div>
        <div className="auth-stats">
          <div><strong>7</strong><span>AI agents</span></div>
          <div><strong>1 flow</strong><span>job → hire</span></div>
          <div><strong>100%</strong><span>explainable scores</span></div>
        </div>
      </section>
      <section className="auth-form-wrap">{children}</section>
    </div>
  );
}
