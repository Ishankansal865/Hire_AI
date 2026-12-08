package com.hireai.service.notify;

import com.hireai.entity.ScheduledInterview;
import com.hireai.entity.enums.MeetingMode;
import com.hireai.entity.enums.ScheduleStatus;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** Builds an iCalendar (.ics) event for a scheduled interview, readable by Google Calendar, Outlook and Apple Calendar. */
public final class CalendarInvite {

    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private CalendarInvite() {}

    public static String of(ScheduledInterview s) {
        var app = s.getApplication();
        String company = app.getJob().getRecruiter().getCompany();
        String summary = s.getRound().label() + " – " + app.getJob().getTitle()
                + (company == null || company.isBlank() ? "" : " (" + company + ")");
        StringBuilder desc = new StringBuilder()
                .append("Candidate: ").append(app.getCandidate().getUser().getFullName()).append("\n")
                .append("Recruiter: ").append(app.getJob().getRecruiter().getFullName()).append("\n")
                .append("Mode: ").append(s.getMode().label()).append("\n");
        if (s.getInterviewerName() != null && !s.getInterviewerName().isBlank()) desc.append("Interviewer: ").append(s.getInterviewerName()).append("\n");
        if (s.getMode() == MeetingMode.ONLINE && s.getLocation() != null) desc.append("Join: ").append(s.getLocation()).append("\n");
        if (s.getNotes() != null && !s.getNotes().isBlank()) desc.append("\n").append(s.getNotes());
        boolean cancelled = s.getStatus() == ScheduleStatus.CANCELLED;

        StringBuilder ics = new StringBuilder();
        line(ics, "BEGIN:VCALENDAR");
        line(ics, "VERSION:2.0");
        line(ics, "PRODID:-//HireAI//Interview scheduling//EN");
        line(ics, "CALSCALE:GREGORIAN");
        line(ics, "METHOD:PUBLISH");
        line(ics, "BEGIN:VEVENT");
        line(ics, "UID:hireai-interview-" + s.getId() + "@hireai");
        line(ics, "SEQUENCE:" + s.getSequence());
        line(ics, "DTSTAMP:" + UTC.format(Instant.now()));
        line(ics, "DTSTART:" + UTC.format(s.getScheduledAt()));
        line(ics, "DTEND:" + UTC.format(s.endsAt()));
        line(ics, "SUMMARY:" + escape((cancelled ? "CANCELLED: " : "") + summary));
        line(ics, "DESCRIPTION:" + escape(desc.toString().trim()));
        if (s.getLocation() != null && !s.getLocation().isBlank()) line(ics, "LOCATION:" + escape(s.getLocation()));
        line(ics, "STATUS:" + (cancelled ? "CANCELLED" : "CONFIRMED"));
        if (!cancelled) {
            line(ics, "BEGIN:VALARM");
            line(ics, "TRIGGER:-PT30M");
            line(ics, "ACTION:DISPLAY");
            line(ics, "DESCRIPTION:" + escape(summary));
            line(ics, "END:VALARM");
        }
        line(ics, "END:VEVENT");
        line(ics, "END:VCALENDAR");
        return ics.toString();
    }

    private static String escape(String v) {
        return v.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r", "").replace("\n", "\\n");
    }

    /** Writes one line, folded at 74 characters as RFC 5545 requires. */
    private static void line(StringBuilder sb, String text) {
        int i = 0;
        while (text.length() - i > 74) {
            sb.append(text, i, i + 74).append("\r\n ");
            i += 74;
        }
        sb.append(text.substring(i)).append("\r\n");
    }
}
