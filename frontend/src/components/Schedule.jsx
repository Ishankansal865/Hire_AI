// 📅 Interview scheduling building blocks: the booking form, small prompt dialogs and a schedule card.
import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { scheduleApi } from '../api/index.js';
import { downloadFile } from '../api/client.js';
import { useUi } from '../context/UiContext.jsx';
import { MODE_OPTIONS, ROUND_OPTIONS, clockTime, relative, slotTime, toLocalInput } from '../utils/format.js';
import Icon from './Icon.jsx';
import { Badge, Person } from './ui.jsx';

const DURATIONS = [30, 45, 60, 90, 120];

function tomorrowAt11() {
  const d = new Date();
  d.setDate(d.getDate() + 1);
  d.setHours(11, 0, 0, 0);
  return d.toISOString();
}

/** Book a new round for an application, or move an existing one (pass `existing`). */
export function ScheduleModal({ application, existing, onClose, onSaved }) {
  const { toast } = useUi();
  const [f, setF] = useState(() => ({
    round: existing?.round ?? 'TECHNICAL',
    when: toLocalInput(existing?.scheduledAt ?? tomorrowAt11()),
    durationMinutes: existing?.durationMinutes ?? 45,
    mode: existing?.mode ?? 'ONLINE',
    location: existing?.location ?? '',
    interviewerName: existing?.interviewerName ?? '',
    notes: existing?.notes ?? '',
  }));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const set = k => e => setF(v => ({ ...v, [k]: e.target.value }));

  useEffect(() => {
    const onKey = e => { if (e.key === 'Escape') onClose(); };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  async function submit(e) {
    e.preventDefault();
    setError(null);
    const at = new Date(f.when);
    if (Number.isNaN(at.getTime())) { setError('Pick a date and time.'); return; }
    if (at.getTime() < Date.now() + 5 * 60000) { setError('Pick a time at least a few minutes in the future.'); return; }
    if (f.mode !== 'PHONE' && !f.location.trim()) { setError(f.mode === 'ONLINE' ? 'Add the meeting link.' : 'Add the address.'); return; }
    const body = { ...f, durationMinutes: Number(f.durationMinutes), scheduledAt: at.toISOString() };
    delete body.when;
    setBusy(true);
    try {
      const saved = existing ? await scheduleApi.reschedule(existing.id, body) : await scheduleApi.create(application.applicationId, body);
      toast.success(existing ? 'Interview rescheduled' : 'Interview scheduled',
        `${application.candidateName} has been notified${existing ? ' about the new time' : ''}.`);
      onSaved?.(saved);
      onClose();
    } catch (err) { setError(err.message); } finally { setBusy(false); }
  }

  const locationLabel = f.mode === 'ONLINE' ? 'Meeting link' : f.mode === 'IN_PERSON' ? 'Address' : 'Phone details (optional)';
  const locationHint = f.mode === 'ONLINE' ? 'https://meet.google.com/…' : f.mode === 'IN_PERSON' ? 'Office, floor, room' : 'The interviewer will call the candidate';

  return createPortal(
    <div className="modal-backdrop" onMouseDown={onClose}>
      <form className="modal modal-wide" role="dialog" aria-modal="true" aria-labelledby="sched-title" onMouseDown={e => e.stopPropagation()} onSubmit={submit}>
        <div className="row gap center-y">
          <span className="modal-icon"><Icon name="calendar" size={22} /></span>
          <div>
            <h2 id="sched-title" style={{ margin: 0 }}>{existing ? 'Reschedule interview' : 'Schedule an interview'}</h2>
            <div className="muted small">{application.candidateName} · {application.jobTitle}</div>
          </div>
        </div>

        <div className="form-grid sched-form">
          <label className="field"><span>Round</span>
            <select value={f.round} onChange={set('round')}>{ROUND_OPTIONS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select>
          </label>
          <label className="field"><span>Duration</span>
            <select value={f.durationMinutes} onChange={set('durationMinutes')}>{DURATIONS.map(m => <option key={m} value={m}>{m} minutes</option>)}</select>
          </label>
          <label className="field span-2"><span>Date and time <span className="muted small">(your time zone)</span></span>
            <input type="datetime-local" value={f.when} min={toLocalInput()} onChange={set('when')} required />
          </label>
          <div className="field span-2"><span>Mode</span>
            <div className="seg" role="radiogroup" aria-label="Mode">
              {MODE_OPTIONS.map(([v, l, icon]) => (
                <button type="button" key={v} role="radio" aria-checked={f.mode === v} className={`seg-btn ${f.mode === v ? 'active' : ''}`}
                  onClick={() => setF(x => ({ ...x, mode: v }))}><Icon name={icon} size={15} />{l}</button>
              ))}
            </div>
          </div>
          <label className="field span-2"><span>{locationLabel}</span>
            <input value={f.location} onChange={set('location')} placeholder={locationHint} maxLength={500} />
          </label>
          <label className="field span-2"><span>Interviewer <span className="muted small">(optional)</span></span>
            <input value={f.interviewerName} onChange={set('interviewerName')} placeholder="e.g. Ananya Mehta, Engineering Manager" maxLength={120} />
          </label>
          <label className="field span-2"><span>Notes for the candidate <span className="muted small">(optional)</span></span>
            <textarea rows={2} value={f.notes} onChange={set('notes')} placeholder="What to prepare, who they will meet…" maxLength={2000} />
          </label>
        </div>
        {error && <div className="alert alert-bad" style={{ margin: '14px 0 0' }}>{error}</div>}
        <p className="muted small" style={{ marginTop: 14 }}><Icon name="mail" size={13} /> The candidate gets a notification and an e-mail with a calendar invite.</p>
        <div className="modal-actions">
          <button type="button" className="btn" onClick={onClose}>Cancel</button>
          <button className="btn btn-primary" disabled={busy}>{busy ? 'Saving…' : existing ? 'Save new time' : 'Schedule interview'}</button>
        </div>
      </form>
    </div>,
    document.body,
  );
}

/** Small dialog with one optional text box (cancel reason, interview outcome). */
export function TextModal({ title, message, label, placeholder, confirmLabel, danger, onClose, onConfirm }) {
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  return createPortal(
    <div className="modal-backdrop" onMouseDown={onClose}>
      <div className="modal" role="dialog" aria-modal="true" onMouseDown={e => e.stopPropagation()}>
        <span className={`modal-icon ${danger ? 'modal-icon-danger' : ''}`}><Icon name={danger ? 'x' : 'check'} size={22} /></span>
        <h2>{title}</h2>
        {message && <p className="muted">{message}</p>}
        <label className="field" style={{ marginTop: 14 }}><span>{label}</span>
          <textarea rows={3} value={text} onChange={e => setText(e.target.value)} placeholder={placeholder} autoFocus />
        </label>
        <div className="modal-actions">
          <button className="btn" onClick={onClose}>Back</button>
          <button className={`btn ${danger ? 'btn-danger-solid' : 'btn-primary'}`} disabled={busy}
            onClick={async () => { setBusy(true); try { await onConfirm(text); onClose(); } finally { setBusy(false); } }}>
            {busy ? 'Saving…' : confirmLabel}
          </button>
        </div>
      </div>
    </div>,
    document.body,
  );
}

/** Recruiter actions on a scheduled round, with their dialogs. Returns { open, dialogs }. */
export function useScheduleActions(onChanged) {
  const { toast } = useUi();
  const [dialog, setDialog] = useState(null);
  const open = (kind, s) => setDialog({ kind, s });
  const close = () => setDialog(null);

  let dialogs = null;
  if (dialog?.kind === 'reschedule') {
    dialogs = <ScheduleModal application={dialog.s} existing={dialog.s} onClose={close} onSaved={onChanged} />;
  } else if (dialog?.kind === 'cancel') {
    dialogs = (
      <TextModal danger title={`Cancel the ${dialog.s.roundLabel.toLowerCase()}?`}
        message={`${dialog.s.candidateName} will be told by notification and e-mail.`}
        label="Reason (optional, shared with the candidate)" placeholder="e.g. The interviewer is unavailable; we will send a new time."
        confirmLabel="Cancel interview" onClose={close}
        onConfirm={async reason => {
          try { onChanged?.(await scheduleApi.cancel(dialog.s.id, reason)); toast.success('Interview cancelled', `${dialog.s.candidateName} has been notified.`); }
          catch (e) { toast.error('Could not cancel', e.message); throw e; }
        }} />
    );
  } else if (dialog?.kind === 'complete') {
    dialogs = (
      <TextModal title="Mark as completed" message="Only you can see these notes."
        label="How did it go? (optional)" placeholder="Strong system design, wants to know more about the team…"
        confirmLabel="Mark completed" onClose={close}
        onConfirm={async outcome => {
          try { onChanged?.(await scheduleApi.complete(dialog.s.id, outcome)); toast.success('Interview marked as completed'); }
          catch (e) { toast.error('Could not update', e.message); throw e; }
        }} />
    );
  }
  return { open, dialogs };
}

export async function addToCalendar(s, toast) {
  try { await downloadFile(scheduleApi.calendarPath(s.id), `interview-${s.id}.ics`); }
  catch (e) { toast?.error('Download failed', e.message); }
}

const isLink = v => /^https?:\/\//i.test(v ?? '');
const MODE_ICON = { ONLINE: 'video', IN_PERSON: 'pin', PHONE: 'phone' };

/** One interview round. `role` is "recruiter" or "candidate". */
export function ScheduleCard({ s, role, onAction, compact }) {
  const { toast } = useUi();
  const past = new Date(s.endsAt) < new Date();
  const live = s.status === 'SCHEDULED' && !past && new Date(s.scheduledAt) - Date.now() < 15 * 60000;
  return (
    <div className={`sched-card ${s.status !== 'SCHEDULED' ? 'sched-done' : ''} ${compact ? 'sched-compact' : ''}`}>
      <div className="sched-time">
        <strong>{clockTime(s.scheduledAt)}</strong>
        <span>{s.durationMinutes} min</span>
      </div>
      <div className="sched-body">
        <div className="row gap-sm wrap">
          <strong>{s.roundLabel}</strong>
          <Badge value={s.status === 'SCHEDULED' && past ? 'IN_PROGRESS' : s.status}>{s.status === 'SCHEDULED' ? (past ? 'Awaiting outcome' : relative(s.scheduledAt)) : undefined}</Badge>
        </div>
        {role === 'recruiter' ? (
          <div className="sched-who"><Person name={s.candidateName} sub={s.jobTitle} to={`/applications/${s.applicationId}`} size={28} /></div>
        ) : (
          <div className="muted small">{s.jobTitle}{s.company ? ` · ${s.company}` : ''}{compact ? ` · ${slotTime(s.scheduledAt)}` : ''}</div>
        )}
        <div className="sched-meta">
          <span><Icon name={MODE_ICON[s.mode]} size={14} />{s.modeLabel}</span>
          {s.location && (isLink(s.location)
            ? <a href={s.location} target="_blank" rel="noreferrer" className="truncate">{s.location}</a>
            : <span className="truncate">{s.location}</span>)}
          {s.interviewerName && <span><Icon name="user" size={14} />{s.interviewerName}</span>}
        </div>
        {s.notes && !compact && <p className="sched-notes">{s.notes}</p>}
        {s.status === 'CANCELLED' && s.cancelReason && <p className="sched-notes">Cancelled: {s.cancelReason}</p>}
        {s.outcome && <p className="sched-notes">Outcome: {s.outcome}</p>}
      </div>
      <div className="sched-actions">
        {s.status === 'SCHEDULED' && s.mode === 'ONLINE' && isLink(s.location) && (live || role === 'candidate') && (
          <a className={`btn btn-sm ${live ? 'btn-primary' : ''}`} href={s.location} target="_blank" rel="noreferrer"><Icon name="video" size={14} />Join</a>
        )}
        {s.status === 'SCHEDULED' && <button className="btn btn-sm" onClick={() => addToCalendar(s, toast)}><Icon name="calendar" size={14} />Add to calendar</button>}
        {role === 'recruiter' && s.status === 'SCHEDULED' && (
          <>
            {past
              ? <button className="btn btn-sm btn-primary" onClick={() => onAction('complete', s)}><Icon name="check" size={14} />Mark completed</button>
              : <button className="btn btn-sm" onClick={() => onAction('reschedule', s)}>Reschedule</button>}
            <button className="btn btn-sm btn-danger" onClick={() => onAction('cancel', s)}>Cancel</button>
          </>
        )}
      </div>
    </div>
  );
}
