import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { jobsApi } from '../../api/index.js';
import { humanize } from '../../utils/format.js';
import { ErrorBox, PageHeader } from '../../components/ui.jsx';
import { useUi } from '../../context/UiContext.jsx';


const TYPES = ['FULL_TIME', 'PART_TIME', 'CONTRACT', 'INTERNSHIP'];

export default function NewJob() {
  const navigate = useNavigate();
  const { toast } = useUi();
  const [f, setF] = useState({
    title: '', department: '', location: '', salaryRange: '', employmentType: 'FULL_TIME',
    experienceMin: '', experienceMax: '', description: '', skills: '', autoPublish: true, shortlistThreshold: 70,
  });
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const set = k => e => setF(s => ({ ...s, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value }));
  const num = v => (v === '' || v == null ? null : Number(v));

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const job = await jobsApi.create({
        title: f.title.trim(),
        department: f.department || null,
        location: f.location || null,
        salaryRange: f.salaryRange || null,
        employmentType: f.employmentType,
        experienceMin: num(f.experienceMin),
        experienceMax: num(f.experienceMax),
        description: f.description.trim(),
        requiredSkills: f.skills.split(',').map(s => s.trim()).filter(Boolean),
        autoPublish: f.autoPublish,
        shortlistThreshold: num(f.shortlistThreshold),
      });
      toast.success('Job created', 'The Job Agent is polishing your post. It will publish automatically.');
      navigate(`/jobs/${job.id}`);
    } catch (err) {
      setError(err);
      setBusy(false);
    }
  }

  return (
    <>
      <PageHeader title="Create a job" back={{ to: '/jobs', label: 'Jobs' }}
        subtitle="Write a rough description. The Job Agent will structure it, extract skills, suggest screening questions and flag non-inclusive wording." />
      <form className="card form-grid" onSubmit={submit}>
        <ErrorBox error={error} />
        <label className="field span-2">
          <span>Job title *</span>
          <input required maxLength={200} value={f.title} onChange={set('title')} placeholder="e.g. Senior Backend Engineer" />
        </label>
        <label className="field"><span>Department</span><input value={f.department} onChange={set('department')} placeholder="Engineering" /></label>
        <label className="field"><span>Location</span><input value={f.location} onChange={set('location')} placeholder="Bengaluru / Remote" /></label>
        <label className="field">
          <span>Employment type</span>
          <select value={f.employmentType} onChange={set('employmentType')}>
            {TYPES.map(t => <option key={t} value={t}>{humanize(t)}</option>)}
          </select>
        </label>
        <label className="field"><span>Salary range</span><input value={f.salaryRange} onChange={set('salaryRange')} placeholder="₹30–45 LPA" /></label>
        <label className="field"><span>Min experience (yrs)</span><input type="number" min={0} value={f.experienceMin} onChange={set('experienceMin')} /></label>
        <label className="field"><span>Max experience (yrs)</span><input type="number" min={0} value={f.experienceMax} onChange={set('experienceMax')} /></label>
        <label className="field span-2">
          <span>Description * <span className="muted">(at least 20 characters)</span></span>
          <textarea required minLength={20} maxLength={20000} rows={9} value={f.description} onChange={set('description')}
            placeholder="What the role is about, what the person will do, what you're looking for…" />
        </label>
        <label className="field span-2">
          <span>Required skills <span className="muted">(comma separated; the agent will add any it finds in the description)</span></span>
          <input value={f.skills} onChange={set('skills')} placeholder="Java, Spring Boot, PostgreSQL, AWS" />
        </label>
        <label className="field">
          <span>Shortlist threshold: <strong>{f.shortlistThreshold}</strong></span>
          <input type="range" min={0} max={100} value={f.shortlistThreshold} onChange={set('shortlistThreshold')} />
          <span className="muted small">Candidates with a match score at or above this are invited to the AI interview automatically.</span>
        </label>
        <label className="check">
          <input type="checkbox" checked={f.autoPublish} onChange={set('autoPublish')} />
          <span>Publish automatically once the Job Agent finishes<br />
            <span className="muted small">Untick to review the AI-enhanced post before it goes live.</span></span>
        </label>
        <div className="span-2 row end">
          <button className="btn btn-primary btn-lg" disabled={busy}>{busy ? 'Creating…' : 'Create job'}</button>
        </div>
      </form>
    </>
  );
}
