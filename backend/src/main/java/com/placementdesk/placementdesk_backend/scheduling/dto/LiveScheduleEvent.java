package com.placementdesk.placementdesk_backend.scheduling.dto;

public record LiveScheduleEvent(
    String eventType,
    Long roundId,
    Long sessionId,
    Long allocationId,
    Long studentId,
    Integer scheduleVersion,
    long timestamp
) {
    public static LiveScheduleEvent forSession(String eventType, Long roundId, Long sessionId, Long allocationId, Long studentId) {
        return new LiveScheduleEvent(eventType, roundId, sessionId, allocationId, studentId, null, System.currentTimeMillis());
    }

    public static LiveScheduleEvent forSchedule(String eventType, Long roundId, Long allocationId, Long studentId, Integer scheduleVersion) {
        return new LiveScheduleEvent(eventType, roundId, null, allocationId, studentId, scheduleVersion, System.currentTimeMillis());
    }
}
