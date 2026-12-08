import { Link } from 'react-router-dom';
import { useUi } from '../../context/UiContext.jsx';
import Icon from '../../components/Icon.jsx';
import { Avatar } from '../../components/ui.jsx';

const FLOW = [
  { who: '👨‍💼', step: 'Recruiter creates a job', agent: '🤖 Job Agent', out: 'Rewrites the post, extracts skills, writes screening questions and flags biased wording.' },
  { who: '👨‍🎓', step: 'Candidate applies', agent: '📄 Resume Agent', out: 'Turns any PDF or Word resume into a structured profile: skills, experience, strengths, red flags.' },
  { who: '🎯', step: 'Match ranking', agent: '🎯 Matching Agent', out: 'Scores every applicant (skills 55%, experience 25%, semantic fit 20%) and shortlists the best automatically.' },
  { who: '🎤', step: 'Real-time AI interview', agent: '🎤 Interview Agent', out: 'Runs a live, adaptive interview: each question builds on the previous answer.' },
  { who: '🧪', step: 'Interview report', agent: '🧪 Evaluation Agent', out: 'Scores technical depth, problem solving, communication and culture, with per-answer feedback.' },
  { who: '🧑‍💼', step: 'Hiring recommendation', agent: '🧑‍💼 Recommendation Agent', out: 'Combines all the evidence into Strong hire / Hire / Hold / No hire, with risks and next steps.' },
  { who: '📊', step: 'Recruiter dashboard', agent: '📊 Analytics Agent', out: 'Spots bottlenecks and skill gaps across your pipeline and tells you what to do next.' },
];

const RECRUITER_FEATURES = [
  ['zap', 'Screen in seconds', 'Every resume is analysed and ranked the moment it arrives.'],
  ['mic', 'Interviews that run themselves', 'Shortlisted candidates take an AI interview whenever it suits them.'],
  ['shield', 'Explainable and fair', 'Fixed, published scoring weights. Protected attributes are ignored. You make the final call.'],
];
const CANDIDATE_FEATURES = [
  ['file', 'Know how you read', 'Try the Resume Analyzer on any job before you apply.'],
  ['clock', 'Interview on your schedule', 'No calendar back-and-forth: start your AI interview when you are ready.'],
  ['inbox', 'Always know where you stand', 'A live timeline shows exactly which step your application is at.'],
];

function PreviewCard() {
  const rows = [['Priya Sharma', 92, 'Strong hire'], ['Arjun Mehta', 78, 'Hire'], ['Neha Iyer', 61, 'Hold']];
  return (
    <div className="preview">
      <div className="preview-bar"><span /><span /><span /><em>hireai · AI Matching</em></div>
      <div className="preview-body">
        <div className="preview-head">
          <strong>Senior Java Backend Engineer</strong>
          <span className="badge badge-good badge-live"><span className="badge-dot" />3 agents working</span>
        </div>
        {rows.map(([name, s, d], i) => (
          <div key={name} className="preview-row" style={{ animationDelay: `${300 + i * 180}ms` }}>
            <Avatar name={name} size={30} />
            <span className="preview-name">{name}</span>
            <span className="preview-track"><span style={{ width: `${s}%` }} /></span>
            <strong>{s}</strong>
            <span className={`badge ${s >= 85 ? 'badge-good' : s >= 70 ? 'badge-good' : 'badge-warn'}`}><span className="badge-dot" />{d}</span>
          </div>
        ))}
        <div className="preview-chat">
          <span className="preview-ai"><Icon name="bot" size={14} /></span>
          <p>Tell me about the most complex problem you solved using Kafka. What trade-offs did you consider?</p>
        </div>
      </div>
    </div>
  );
}

export default function Landing() {
  const { isDark, toggleTheme, openPalette } = useUi();
  return (
    <div className="landing">
      <header className="landing-nav">
        <Link to="/" className="brand"><span className="brand-mark">H</span><span className="brand-text">Hire<span className="brand-ai">AI</span></span></Link>
        <nav>
          <a href="#how">How it works</a>
          <a href="#features">Features</a>
          <Link to="/jobs">Jobs</Link>
        </nav>
        <div className="row gap-sm">
          <button className="icon-btn" onClick={openPalette} aria-label="Search (Ctrl+K)"><Icon name="search" size={17} /></button>
          <button className="icon-btn" onClick={toggleTheme} aria-label={isDark ? 'Switch to light mode' : 'Switch to dark mode'}>
            <Icon name={isDark ? 'sun' : 'moon'} size={17} />
          </button>
          <Link className="btn btn-ghost" to="/login">Log in</Link>
          <Link className="btn btn-primary" to="/register">Get started</Link>
        </div>
      </header>

      <section className="landing-hero">
        <div className="landing-hero-text">
          <span className="pill"><Icon name="sparkles" size={14} /> 7 AI agents · one hiring pipeline</span>
          <h1>Hire better people, <span className="grad-text">faster</span>, with an AI team that never sleeps.</h1>
          <p>HireAI writes your job post, reads every resume, ranks applicants, interviews the shortlist in real time and hands you a clear, explainable recommendation. You just make the call.</p>
          <div className="row gap-sm wrap">
            <Link className="btn btn-primary btn-lg" to="/register">Start hiring free <Icon name="arrowRight" size={16} /></Link>
            <Link className="btn btn-lg" to="/jobs">I'm looking for a job</Link>
          </div>
          <div className="trust">
            <span><Icon name="check" size={15} /> No credit card</span>
            <span><Icon name="check" size={15} /> Works without an API key</span>
            <span><Icon name="check" size={15} /> Human makes the final decision</span>
          </div>
        </div>
        <PreviewCard />
      </section>

      <section id="how" className="landing-section">
        <span className="eyebrow">How it works</span>
        <h2 className="section-title">From job post to hiring decision, end to end</h2>
        <ol className="agent-flow">
          {FLOW.map((f, i) => (
            <li key={f.step} style={{ animationDelay: `${i * 70}ms` }}>
              <span className="agent-flow-num">{i + 1}</span>
              <div>
                <span className="agent-flow-agent">{f.agent}</span>
                <h3>{f.step}</h3>
                <p className="muted">{f.out}</p>
              </div>
            </li>
          ))}
        </ol>
      </section>

      <section id="features" className="landing-section">
        <div className="feature-cols">
          <div className="feature-col">
            <span className="eyebrow">For recruiters</span>
            <h2 className="section-title">Your shortlist, ready before your coffee is</h2>
            {RECRUITER_FEATURES.map(([icon, t, d]) => (
              <div key={t} className="feature"><span className="feature-icon"><Icon name={icon} size={18} /></span><div><strong>{t}</strong><p className="muted">{d}</p></div></div>
            ))}
            <Link className="btn btn-primary" to="/register">Post your first job</Link>
          </div>
          <div className="feature-col">
            <span className="eyebrow">For candidates</span>
            <h2 className="section-title">A fair, fast process you can actually follow</h2>
            {CANDIDATE_FEATURES.map(([icon, t, d]) => (
              <div key={t} className="feature"><span className="feature-icon"><Icon name={icon} size={18} /></span><div><strong>{t}</strong><p className="muted">{d}</p></div></div>
            ))}
            <Link className="btn" to="/jobs">Browse open roles</Link>
          </div>
        </div>
      </section>

      <section className="landing-section">
        <div className="score-band">
          <div>
            <span className="eyebrow" style={{ color: '#a5f3fc', WebkitTextFillColor: '#a5f3fc', background: 'none' }}>Explainable by design</span>
            <h2>Every score has a formula you can read</h2>
          </div>
          <div className="score-formulas">
            <div><strong>Match</strong><span>skills 55% · experience 25% · semantic fit 20%</span></div>
            <div><strong>Interview</strong><span>technical 40% · problem solving 25% · communication 20% · culture 15%</span></div>
            <div><strong>Recommendation</strong><span>match 35% + interview 65%, and the AI can move it at most one level</span></div>
          </div>
        </div>
      </section>

      <section className="landing-cta">
        <h2>Ready to meet your AI hiring team?</h2>
        <p>Create a free account in under a minute. Recruiters and candidates both welcome.</p>
        <div className="row gap-sm wrap" style={{ justifyContent: 'center' }}>
          <Link className="btn btn-primary btn-lg" to="/register">Create free account</Link>
          <Link className="btn btn-lg" to="/login">Log in</Link>
        </div>
      </section>

      <footer className="landing-foot">
        <span className="brand"><span className="brand-mark">H</span><span className="brand-text">Hire<span className="brand-ai">AI</span></span></span>
        <span className="muted small">Multi-agent AI hiring platform · React + Spring Boot · © {new Date().getFullYear()}</span>
      </footer>
    </div>
  );
}
