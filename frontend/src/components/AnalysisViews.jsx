import { BulletList, Chips, ScoreBar, ScoreRing } from './ui.jsx';

/** Resume Agent output (the backend's ResumeView). */
export function ResumeAnalysis({ resume: r }) {
  if (!r) return null;
  return (
    <div className="stack">
      <div className="facts">
        <div><span className="muted small">Name</span><strong>{r.candidateName || '–'}</strong></div>
        <div><span className="muted small">Current title</span><strong>{r.currentTitle || '–'}</strong></div>
        <div><span className="muted small">Experience</span>
          <strong>{r.totalExperienceYears ? `${Number(r.totalExperienceYears).toFixed(1).replace(/\.0$/, '')} yrs` : '–'}</strong></div>
        <div><span className="muted small">Contact</span><strong className="truncate">{r.email || r.phone || '–'}</strong></div>
      </div>
      {r.summary && <p>{r.summary}</p>}
      <div><h4>Skills</h4><Chips items={r.skills} /></div>
      <div className="two-col">
        <div><h4>Experience</h4><BulletList items={r.experience} /></div>
        <div>
          <h4>Education</h4><BulletList items={r.education} />
          {r.certifications?.length > 0 && <><h4>Certifications</h4><BulletList items={r.certifications} /></>}
        </div>
      </div>
      <div className="two-col">
        <div><h4>Strengths</h4><BulletList items={r.strengths} /></div>
        <div><h4>Red flags</h4><BulletList items={r.redFlags} /></div>
      </div>
    </div>
  );
}

/** Matching Agent output (the backend's MatchView). */
export function MatchBreakdown({ match: m, threshold }) {
  if (!m) return null;
  return (
    <div className="stack">
      <div className="row gap center-y">
        <ScoreRing value={m.overallScore} label="Match" />
        <div className="grow stack-sm">
          <ScoreBar label="Skills" weight="55%" value={m.skillScore} />
          <ScoreBar label="Experience" weight="25%" value={m.experienceScore} />
          <ScoreBar label="Semantic fit" weight="20%" value={m.semanticScore} />
        </div>
      </div>
      {m.rationale && <p>{m.rationale}</p>}
      <div><h4>Matched skills</h4><Chips items={m.matchedSkills} tone="good" /></div>
      <div><h4>Missing skills</h4><Chips items={m.missingSkills} tone="bad" /></div>
      {threshold != null && (
        <p className="muted small">
          {m.overallScore >= threshold ? '✓ Above' : '✗ Below'} this job's shortlist threshold of {threshold}.
        </p>
      )}
    </div>
  );
}
