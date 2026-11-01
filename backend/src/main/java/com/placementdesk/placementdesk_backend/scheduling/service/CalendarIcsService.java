package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Generates RFC 5545 compliant iCalendar (.ics) feeds for student interview schedules.
 */
@Service
public class CalendarIcsService {

    private static final ZoneId CAMPUS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final ZoneId UTC_ZONE = ZoneId.of("UTC");
    private static final DateTimeFormatter ICS_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(UTC_ZONE);

    /**
     * Generates a single-event .ics file for an interview allocation.
     */
    public String generateIcsForAllocation(InterviewAllocation allocation) {
        return generateIcsForAllocations(List.of(allocation));
    }

    /**
     * Generates a multi-event .ics file for a list of interview allocations.
     */
    public String generateIcsForAllocations(List<InterviewAllocation> allocations) {
        StringBuilder sb = new StringBuilder();
        String dtstamp = ICS_DATE_TIME_FORMATTER.format(Instant.now());

        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:-//PlacementDesk//Campus Placement Scheduling//EN\r\n");
        sb.append("CALSCALE:GREGORIAN\r\n");
        sb.append("METHOD:PUBLISH\r\n");

        for (InterviewAllocation alloc : allocations) {
            String uid = "interview-allocation-" + alloc.getId() + "@placementdesk";
            String dtstart = formatToUtcIcs(alloc.getStartTime());
            String dtend = formatToUtcIcs(alloc.getEndTime());

            String companyName = alloc.getDrive() != null && alloc.getDrive().getCompany() != null
                ? alloc.getDrive().getCompany().getName()
                : (alloc.getDrive() != null ? alloc.getDrive().getTitle() : "Placement Drive");

            String roundName = alloc.getRound() != null
                ? "Round " + alloc.getRound().getRoundSequence() + " (" + alloc.getRound().getName() + ")"
                : "Interview Round";

            String summary = "Interview: " + companyName + " - " + roundName;

            String roomName = alloc.getRoom() != null ? alloc.getRoom().getName() : "TBD";
            String building = alloc.getRoom() != null && alloc.getRoom().getBuilding() != null
                ? alloc.getRoom().getBuilding()
                : "";
            String location = building.isEmpty() ? roomName : roomName + ", " + building;

            String panelName = alloc.getPanel() != null ? alloc.getPanel().getName() : "Evaluation Panel";
            String interviewer = alloc.getPanelMember() != null ? alloc.getPanelMember().getName() : "";

            StringBuilder desc = new StringBuilder();
            desc.append("Interview for ").append(companyName).append(" - ").append(roundName).append(".\n");
            desc.append("Venue: ").append(location).append(".\n");
            desc.append("Panel: ").append(panelName);
            if (!interviewer.isEmpty()) {
                desc.append(" (Interviewer: ").append(interviewer).append(")");
            }
            desc.append(".\n");
            desc.append("Schedule Version: v").append(alloc.getScheduleVersion()).append(".\n");
            if (alloc.getNotes() != null && !alloc.getNotes().isBlank()) {
                desc.append("Notes: ").append(alloc.getNotes().trim()).append(".\n");
            }
            if ("CANCELLED".equalsIgnoreCase(alloc.getStatus())) {
                desc.append("STATUS: CANCELLED");
                if (alloc.getCancellationReason() != null) {
                    desc.append(" (Reason: ").append(alloc.getCancellationReason()).append(")");
                }
                desc.append(".\n");
            }

            String status = "CANCELLED".equalsIgnoreCase(alloc.getStatus()) ? "CANCELLED" : "CONFIRMED";

            sb.append("BEGIN:VEVENT\r\n");
            sb.append("UID:").append(escapeIcs(uid)).append("\r\n");
            sb.append("DTSTAMP:").append(dtstamp).append("\r\n");
            sb.append("DTSTART:").append(dtstart).append("\r\n");
            sb.append("DTEND:").append(dtend).append("\r\n");
            sb.append("SUMMARY:").append(escapeIcs(summary)).append("\r\n");
            sb.append("DESCRIPTION:").append(escapeIcs(desc.toString())).append("\r\n");
            sb.append("LOCATION:").append(escapeIcs(location)).append("\r\n");
            sb.append("STATUS:").append(status).append("\r\n");
            sb.append("END:VEVENT\r\n");
        }

        sb.append("END:VCALENDAR\r\n");
        return sb.toString();
    }

    private String formatToUtcIcs(LocalDateTime localDateTime) {
        if (localDateTime == null) {
            return ICS_DATE_TIME_FORMATTER.format(Instant.now());
        }
        Instant instant = localDateTime.atZone(CAMPUS_ZONE).toInstant();
        return ICS_DATE_TIME_FORMATTER.format(instant);
    }

    private String escapeIcs(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                   .replace(";", "\\;")
                   .replace(",", "\\,")
                   .replace("\r\n", "\\n")
                   .replace("\n", "\\n");
    }
}
