import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { scheduleApi } from '../../api/index.js';
import { ScheduleCard, useScheduleActions } from '../../components/Schedule.jsx';
import { SkeletonCards } from '../../components/Skeleton.jsx';
import { Empty, ErrorBox, PageHeader, Stat } from '../../components/ui.jsx';
import { isRecruiter, useAuth } from '../../context/AuthContext.jsx';
import { useLoad } from '../../hooks/useLoad.js';
import { dayLabel } from '../../utils/format.js';

function groupByDay(items) {
  const groups = [];
  for (const s of items) {
    const key = new Date(s.scheduledAt).toDateString();
    const last = groups[groups.length - 1];
    if (last?.key === key) last.items.push(s);
    else groups.push({ key, label: dayLabel(s.scheduledAt), items: [s] });
  }
  return groups;
}

/** 📅 Interview schedule — recruiters see every round they booked, candidates see their own. */
export default function Schedule() {
  const { user } = useAuth();
  const recruiter = isRecruiter(user);
  const [tab, setTab] = useState('upcoming');
  const { data, error, loading, reload, setData } = useLoad(recruiter ? scheduleApi.forRecruiter : scheduleApi.mine, [recruiter], { interval: 30000 });
  const replace = s => setData(list => list.map(x => (x.id === s.id ? s : x)));
  const { open, dialogs } = useScheduleActions(replace);

  const { upcoming, past, stats } = useMemo(() => {
    const now = Date.now();
    const list = data ?? [];
    const up = list.filter(s => s.status === 'SCHEDULED' && new Date(s.endsAt) > now);
    const awaiting = list.filter(s => s.status === 'SCHEDULED' && new Date(s.endsAt) <= now);
    const done = list.filter(s => s.status !== 'SCHEDULED').concat(awaiting).sort((a, b) => new Date(b.scheduledAt) - new Date(a.scheduledAt));
    const endOfToday = new Date(); endOfToday.setHours(23, 59, 59, 999);
    const inWeek = now + 7 * 86400000;
    return {
      upcoming: up, past: done,
      stats: {
        today: up.filter(s => new Date(s.scheduledAt) <= endOfToday).length,
        week: up.filter(s => new Date(s.scheduledAt) <= inWeek).length,
        awaiting: awaiting.length,
      },
    };
  }, [data]);

  const shown = tab === 'upcoming' ? upcoming : past;

  return (
    <>
      <PageHeader eyebrow="Interview scheduling" title="Interview schedule"
        subtitle={recruiter
          ? 'Human interview rounds after the AI interview. Every booking, change and reminder is sent to the candidate as a notification and an e-mail with a calendar invite.'
          : 'Your upcoming interview rounds. You get a notification and an e-mail for every change, and a reminder the day before.'} />
      <ErrorBox error={error} onRetry={reload} />
      {recruiter && data && (
        <div className="stats stats-3 sched-stats">
          <Stat label="Today" value={stats.today} icon="clock" hint="interviews left today" />
          <Stat label="Next 7 days" value={stats.week} icon="calendar" hint="scheduled rounds" tone="violet" />
          <Stat label="Awaiting outcome" value={stats.awaiting} icon="clipboard" hint="mark as completed" tone="amber" />
        </div>
      )}
      <div className="tabs" role="tablist">
        <button role="tab" aria-selected={tab === 'upcoming'} className={`tab ${tab === 'upcoming' ? 'active' : ''}`} onClick={() => setTab('upcoming')}>
          Upcoming <span className="tab-count">{upcoming.length}</span>
        </button>
        <button role="tab" aria-selected={tab === 'past'} className={`tab ${tab === 'past' ? 'active' : ''}`} onClick={() => setTab('past')}>
          Past and cancelled <span className="tab-count">{past.length}</span>
        </button>
      </div>
      {loading ? <SkeletonCards count={2} /> : shown.length === 0 ? (
        <Empty icon="calendar" title={tab === 'upcoming' ? 'No upcoming interviews' : 'Nothing here yet'}>
          {tab === 'upcoming' && (recruiter
            ? <>Open a shortlisted candidate from <Link to="/matching">AI Matching</Link> or the <Link to="/dashboard">dashboard</Link> and click <strong>Schedule interview</strong>.</>
            : 'When a recruiter books an interview round with you, it shows up here.')}
        </Empty>
      ) : (
        <div className="stack">
          {groupByDay(shown).map(g => (
            <section key={g.key} className="sched-day">
              <h3 className="sched-day-label">{g.label}</h3>
              <div className="stack-sm">
                {g.items.map(s => <ScheduleCard key={s.id} s={s} role={recruiter ? 'recruiter' : 'candidate'} onAction={open} />)}
              </div>
            </section>
          ))}
        </div>
      )}
      {dialogs}
    </>
  );
}
