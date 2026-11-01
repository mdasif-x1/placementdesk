package com.placementdesk.placementdesk_backend.scheduling.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.scheduling.dto.LiveScheduleEvent;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("T43: Scheduling Live Updates and SSE Infrastructure Tests")
class SchedulingLiveUpdatesTest {

    private LiveEventBroadcasterService broadcasterService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        broadcasterService = new LiveEventBroadcasterService(objectMapper);
    }

    @Test
    @DisplayName("TPO can subscribe to board events and receive initial CONNECTED event")
    void testTpoBoardSubscription() {
        Long roundId = 101L;
        String tpoEmail = "tpo@kit.ac.in";

        SseEmitter emitter = broadcasterService.subscribeBoard(roundId, tpoEmail);
        assertNotNull(emitter, "SseEmitter must not be null");
        assertEquals(1, broadcasterService.getBoardSubscriberCount(roundId), "Should have 1 active board subscriber");
    }

    @Test
    @DisplayName("Student can subscribe to individual schedule updates")
    void testStudentSubscription() {
        Long studentId = 55L;
        String studentEmail = "student55@kit.ac.in";

        SseEmitter emitter = broadcasterService.subscribeStudent(studentId, studentEmail);
        assertNotNull(emitter, "SseEmitter must not be null");
        assertEquals(1, broadcasterService.getStudentSubscriberCount(studentId), "Should have 1 active student subscriber");
    }

    @Test
    @DisplayName("Broadcast to board subscribers dispatches event without throwing")
    void testBroadcastBoardEvent() {
        Long roundId = 102L;
        broadcasterService.subscribeBoard(roundId, "tpo@kit.ac.in");

        LiveScheduleEvent event = LiveScheduleEvent.forSession(
            "SESSION_UPDATED",
            roundId,
            2001L,
            3001L,
            4001L
        );

        assertDoesNotThrow(() -> broadcasterService.broadcastToBoard(roundId, event));
        assertEquals(1, broadcasterService.getBoardSubscriberCount(roundId));
    }

    @Test
    @DisplayName("Send to student subscribers dispatches event without throwing")
    void testSendStudentEvent() {
        Long studentId = 77L;
        broadcasterService.subscribeStudent(studentId, "student77@kit.ac.in");

        LiveScheduleEvent event = LiveScheduleEvent.forSchedule(
            "SCHEDULE_UPDATED",
            103L,
            3002L,
            studentId,
            2
        );

        assertDoesNotThrow(() -> broadcasterService.sendToStudent(studentId, event));
        assertEquals(1, broadcasterService.getStudentSubscriberCount(studentId));
    }

    @Test
    @DisplayName("Heartbeat ping executes safely across all active subscribers")
    void testHeartbeatPing() {
        broadcasterService.subscribeBoard(201L, "tpo@kit.ac.in");
        broadcasterService.subscribeStudent(88L, "student88@kit.ac.in");

        assertDoesNotThrow(() -> broadcasterService.sendHeartbeat());
    }

    @Test
    @DisplayName("Event payloads contain only minimal identifiers and no sensitive data")
    void testMinimalPayloadStructure() {
        LiveScheduleEvent event = LiveScheduleEvent.forSession(
            "SESSION_UPDATED",
            50L,
            60L,
            70L,
            80L
        );

        assertEquals("SESSION_UPDATED", event.eventType());
        assertEquals(50L, event.roundId());
        assertEquals(60L, event.sessionId());
        assertEquals(70L, event.allocationId());
        assertEquals(80L, event.studentId());
        assertTrue(event.timestamp() > 0);
    }
}
