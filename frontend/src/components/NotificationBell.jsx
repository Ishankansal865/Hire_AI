import { useCallback, useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { useNavigate } from 'react-router-dom';
import { notificationsApi } from '../api/index.js';
import { useAuth } from '../context/AuthContext.jsx';
import { useUi } from '../context/UiContext.jsx';
import { relative } from '../utils/format.js';
import Icon from './Icon.jsx';

const ICON = {
  APPLICATION_RECEIVED: 'inbox', NEW_APPLICATION: 'inbox', SHORTLISTED: 'target', CANDIDATE_SHORTLISTED: 'target',
  INTERVIEW_COMPLETED: 'mic', INTERVIEW_FINISHED: 'mic', RECOMMENDATION_READY: 'sparkles', OFFER: 'trophy',
  NOT_SELECTED: 'file', INTERVIEW_SCHEDULED: 'calendar', INTERVIEW_BOOKED: 'calendar', INTERVIEW_RESCHEDULED: 'calendar',
  INTERVIEW_CANCELLED: 'x', INTERVIEW_REMINDER: 'clock',
};

/** 🔔 Bell with unread count; polls every 20 s and shows a toast when something new arrives. */
export default function NotificationBell({ className = '' }) {
  const { user } = useAuth();
  const { toast } = useUi();
  const navigate = useNavigate();
  const [data, setData] = useState(null);
  const [open, setOpen] = useState(false);
  const lastSeen = useRef(null);
  const box = useRef(null);
  const panel = useRef(null);
  const [pos, setPos] = useState(null);

  const load = useCallback(async () => {
    try {
      const d = await notificationsApi.list(25);
      const newest = d.items[0];
      if (lastSeen.current != null && newest && newest.id > lastSeen.current && !newest.read) toast.info(newest.title, newest.message);
      if (newest) lastSeen.current = Math.max(lastSeen.current ?? 0, newest.id);
      else if (lastSeen.current == null) lastSeen.current = 0;
      setData(d);
    } catch { /* offline: keep the last list */ }
  }, [toast]);

  useEffect(() => {
    if (!user) return undefined;
    load();
    const t = setInterval(load, 20000);
    window.addEventListener('focus', load);
    return () => { clearInterval(t); window.removeEventListener('focus', load); };
  }, [user, load]);

  useEffect(() => {
    if (!open) return undefined;
    const onDown = e => {
      if (box.current?.contains(e.target) || panel.current?.contains(e.target)) return;
      setOpen(false);
    };
    const onKey = e => { if (e.key === 'Escape') setOpen(false); };
    document.addEventListener('mousedown', onDown);
    window.addEventListener('keydown', onKey);
    return () => { document.removeEventListener('mousedown', onDown); window.removeEventListener('keydown', onKey); };
  }, [open]);

  if (!user) return null;
  const unread = data?.unread ?? 0;

  async function openItem(n) {
    setOpen(false);
    if (!n.read) { try { await notificationsApi.read(n.id); } catch { /* ignore */ } }
    if (n.link) navigate(n.link);
    load();
  }

  async function readAll() {
    try { await notificationsApi.readAll(); load(); } catch (e) { toast.error('Could not update', e.message); }
  }

  return (
    <div className={`bell-wrap ${className}`} ref={box}>
      <button className="bell-btn" onClick={e => {
        const r = e.currentTarget.getBoundingClientRect();
        const width = Math.min(370, window.innerWidth - 24);
        setPos({ top: r.bottom + 10, left: Math.max(12, Math.min(r.left, window.innerWidth - width - 12)), width });
        setOpen(o => !o); if (!open) load();
      }}
        aria-label={unread ? `${unread} unread notifications` : 'Notifications'} aria-expanded={open}>
        <Icon name="bell" size={17} />
        {unread > 0 && <span className="bell-count">{unread > 9 ? '9+' : unread}</span>}
      </button>
      {open && pos && createPortal(
        <div className="bell-panel" ref={panel} role="dialog" aria-label="Notifications" style={{ top: pos.top, left: pos.left, width: pos.width }}>
          <div className="bell-head">
            <strong>Notifications</strong>
            {unread > 0 && <button className="link-btn" onClick={readAll}>Mark all as read</button>}
          </div>
          <div className="bell-list">
            {!data ? <div className="bell-empty">Loading…</div> : data.items.length === 0 ? (
              <div className="bell-empty"><Icon name="bell" size={22} /><span>You're all caught up.</span></div>
            ) : data.items.map(n => (
              <button key={n.id} className={`bell-item ${n.read ? '' : 'unread'}`} onClick={() => openItem(n)}>
                <span className={`bell-icon bell-icon-${n.type === 'OFFER' ? 'good' : n.type.includes('CANCEL') || n.type === 'NOT_SELECTED' ? 'muted' : 'accent'}`}>
                  <Icon name={ICON[n.type] ?? 'sparkles'} size={15} />
                </span>
                <span className="bell-text">
                  <strong>{n.title}</strong>
                  <span>{n.message}</span>
                  <small>{relative(n.createdAt)}{n.emailStatus === 'SENT' && <> · <Icon name="mail" size={11} /> e-mailed</>}</small>
                </span>
                {!n.read && <span className="bell-dot" aria-label="Unread" />}
              </button>
            ))}
          </div>
          {data && !data.emailEnabled && (
            <div className="bell-foot"><Icon name="mail" size={13} /> E-mail sending is off. Notifications appear here only.</div>
          )}
        </div>,
        document.body,
      )}
    </div>
  );
}
