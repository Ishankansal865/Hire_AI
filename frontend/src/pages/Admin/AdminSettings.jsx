import { useEffect, useState } from 'react';
import { adminApi } from '../../api/index.js';
import { useUi } from '../../context/UiContext.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { dateTime } from '../../utils/format.js';
import { Card, ErrorBox, PageHeader } from '../../components/ui.jsx';
import { SkeletonPage } from '../../components/Skeleton.jsx';
import Icon from '../../components/Icon.jsx';

/** Read-only facts about the running backend. */
export function SystemFacts({ system: s }) {
  const ok = (v, yes, no) => <span className={`badge ${v ? 'badge-good' : 'badge-muted'}`}><span className="badge-dot" />{v ? yes : no}</span>;
  return (
    <ul className="list kv-list">
      <li><span className="muted">Database</span><strong>{s.database}</strong></li>
      <li><span className="muted">AI model (LLM)</span>{ok(s.llmConfigured, s.llmModel, 'Not configured · fallback')}</li>
      <li><span className="muted">E-mail (SMTP)</span>{ok(s.smtpConfigured, 'Configured', 'Not configured')}</li>
      <li><span className="muted">Java</span><strong>{s.javaVersion}</strong></li>
      <li><span className="muted">Running since</span><strong>{dateTime(s.startedAt)}</strong></li>
      <li><span className="muted">Version</span><strong>{s.version}</strong></li>
    </ul>
  );
}

function Toggle({ label, hint, checked, onChange, disabledNote }) {
  return (
    <label className="setting-row">
      <div>
        <strong>{label}</strong>
        <span className="muted small">{hint}</span>
        {disabledNote && <span className="small text-warn">{disabledNote}</span>}
      </div>
      <span className="switch">
        <input type="checkbox" checked={checked} onChange={e => onChange(e.target.checked)} />
        <span className="switch-track"><span className="switch-thumb" /></span>
      </span>
    </label>
  );
}

function NumberRow({ label, hint, value, min, max, suffix, onChange }) {
  return (
    <label className="setting-row">
      <div><strong>{label}</strong><span className="muted small">{hint}</span></div>
      <span className="row gap-sm setting-num">
        <input type="number" min={min} max={max} value={value} onChange={e => onChange(e.target.value === '' ? '' : Number(e.target.value))} />
        {suffix && <span className="muted small">{suffix}</span>}
      </span>
    </label>
  );
}

/** Platform-wide switches: sign-ups, AI pipeline defaults, LLM and e-mail. */
export default function AdminSettings() {
  const { toast } = useUi();
  const { data, error, loading, reload, setData } = useLoad(() => adminApi.settings(), []);
  const [form, setForm] = useState(null);
  const [busy, setBusy] = useState(false);
  useEffect(() => { if (data) setForm(data.settings); }, [data]);

  const set = k => v => setForm(f => ({ ...f, [k]: v }));
  const dirty = form && data && JSON.stringify(form) !== JSON.stringify(data.settings);

  const save = async () => {
    setBusy(true);
    try {
      const res = await adminApi.saveSettings(form);
      setData(res);
      toast.success('Settings saved', 'Changes apply straight away.');
    } catch (e) {
      toast.error('Could not save', e.message);
    } finally { setBusy(false); }
  };

  return (
    <>
      <PageHeader eyebrow="Administration" title="Platform settings" subtitle="Changes are stored in the database and apply immediately, no restart needed."
        actions={form && <div className="row gap-sm">
          <button className="btn" disabled={!dirty || busy} onClick={() => setForm(data.settings)}>Discard</button>
          <button className="btn btn-primary" disabled={!dirty || busy} onClick={save}><Icon name="check" size={16} />{busy ? 'Saving…' : 'Save changes'}</button>
        </div>} />
      <ErrorBox error={error} onRetry={reload} />
      {loading && !form ? <SkeletonPage /> : form && (
        <div className="dash-grid">
          <div className="stack">
            <Card title="Sign-ups" icon="user">
              <Toggle label="Candidates can create accounts" hint="Turn off to stop new candidate registrations. Existing candidates can still log in."
                checked={form.candidateSignupOpen} onChange={set('candidateSignupOpen')} />
              <Toggle label="Recruiters can create accounts" hint="Turn off to add recruiters only from the Users page."
                checked={form.recruiterSignupOpen} onChange={set('recruiterSignupOpen')} />
            </Card>
            <Card title="AI pipeline defaults" icon="sparkles">
              <NumberRow label="Default shortlist threshold" hint="Match score a candidate needs to be shortlisted, for new jobs that don't set their own (0–100)."
                value={form.defaultShortlistThreshold} min={0} max={100} suffix="/ 100" onChange={set('defaultShortlistThreshold')} />
              <NumberRow label="AI interview questions" hint="How many questions the Interview Agent asks (3–12). Applies to new interviews."
                value={form.interviewMaxQuestions} min={3} max={12} suffix="questions" onChange={set('interviewMaxQuestions')} />
            </Card>
            <Card title="Services" icon="zap">
              <Toggle label="Use the AI model (LLM)" hint="When off, every agent uses its built-in rule-based fallback."
                checked={form.aiEnabled} onChange={set('aiEnabled')}
                disabledNote={!data.system.llmConfigured ? 'No API key is set, so agents use the fallback either way.' : null} />
              <Toggle label="Send e-mail notifications" hint="When off, in-app notifications still work but no e-mails are sent."
                checked={form.emailEnabled} onChange={set('emailEnabled')}
                disabledNote={!data.system.smtpConfigured ? 'SMTP is not configured, so no e-mails are sent either way.' : null} />
            </Card>
          </div>
          <div className="stack">
            <Card title="System" icon="shield"><SystemFacts system={data.system} /></Card>
          </div>
        </div>
      )}
    </>
  );
}
