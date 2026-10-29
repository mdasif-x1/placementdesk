package com.placementdesk.placementdesk_backend.scheduling.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.scheduling.dto.LiveScheduleEvent;
import com.placementdesk.placementdesk_backend.shared.config.CorrelationIdFilter;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Manages Server-Sent Events (SSE) connections for TPO operations boards and student schedules (T43).
 * Emits minimal event payloads prompting client authoritative refetch, with connection cleanup,
 * heartbeat pings, and thread-safe subscriber tracking.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LiveEventBroadcasterService {

    private final ObjectMapper objectMapper;

    // Default connection timeout: 45 seconds (clients reconnect automatically or fall back)
    private static final long SSE_TIMEOUT_MS = 45_000L;

    // Scoped subscribers by round ID for TPO operations board
    private final Map<Long, List<SseEmitter>> boardSubscribers = new ConcurrentHashMap<>();

    // Scoped subscribers by student ID for individual candidate schedules
    private final Map<Long, List<SseEmitter>> studentSubscribers = new ConcurrentHashMap<>();

    /**
     * Subscribes a TPO client to live placement-day board events for a specific drive round.
     */
    public SseEmitter subscribeBoard(Long roundId, String tpoEmail) {
        String correlationId = CorrelationIdFilter.getCurrentCorrelationId();
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);

        boardSubscribers.computeIfAbsent(roundId, r -> new CopyOnWriteArrayList<>()).add(emitter);
        log.info("[{}] TPO {} subscribed to board events for round {}", correlationId, tpoEmail, roundId);

        emitter.onCompletion(() -> removeBoardSubscriber(roundId, emitter));
        emitter.onTimeout(() -> {
            emitter.complete();
            removeBoardSubscriber(roundId, emitter);
        });
        emitter.onError(ex -> {
            emitter.complete();
            removeBoardSubscriber(roundId, emitter);
        });

        // Send initial connected event
        try {
            emitter.send(SseEmitter.event()
                .name("CONNECTED")
                .data(Map.of("type", "CONNECTED", "roundId", roundId, "timestamp", System.currentTimeMillis())));
        } catch (IOException e) {
            log.warn("Failed to send initial CONNECTED event to board subscriber: {}", e.getMessage());
            removeBoardSubscriber(roundId, emitter);
        }

        return emitter;
    }

    /**
     * Subscribes an authenticated student to their individual schedule and notification events.
     */
    public SseEmitter subscribeStudent(Long studentId, String studentEmail) {
        String correlationId = CorrelationIdFilter.getCurrentCorrelationId();
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);

        studentSubscribers.computeIfAbsent(studentId, s -> new CopyOnWriteArrayList<>()).add(emitter);
        log.info("[{}] Student {} (ID: {}) subscribed to schedule live events", correlationId, studentEmail, studentId);

        emitter.onCompletion(() -> removeStudentSubscriber(studentId, emitter));
        emitter.onTimeout(() -> {
            emitter.complete();
            removeStudentSubscriber(studentId, emitter);
        });
        emitter.onError(ex -> {
            emitter.complete();
            removeStudentSubscriber(studentId, emitter);
        });

        // Send initial connected event
        try {
            emitter.send(SseEmitter.event()
                .name("CONNECTED")
                .data(Map.of("type", "CONNECTED", "studentId", studentId, "timestamp", System.currentTimeMillis())));
        } catch (IOException e) {
            log.warn("Failed to send initial CONNECTED event to student subscriber: {}", e.getMessage());
            removeStudentSubscriber(studentId, emitter);
        }

        return emitter;
    }

    /**
     * Transactional listener: receives domain schedule events AFTER commit and broadcasts minimal payloads.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onLiveScheduleEvent(LiveScheduleEvent event) {
        String correlationId = CorrelationIdFilter.getCurrentCorrelationId();
        log.debug("[{}] Broadcasting live event {} for round {} / allocation {}",
            correlationId, event.eventType(), event.roundId(), event.allocationId());

        // 1. If round ID present, notify board subscribers for that round
        if (event.roundId() != null) {
            broadcastToBoard(event.roundId(), event);
        }

        // 2. If student ID present, notify specific student subscriber
        if (event.studentId() != null) {
            sendToStudent(event.studentId(), event);
        }
    }

    /**
     * Direct broadcast helper for board updates.
     */
    public void broadcastToBoard(Long roundId, LiveScheduleEvent event) {
        List<SseEmitter> emitters = boardSubscribers.get(roundId);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                    .name(event.eventType())
                    .data(event));
            } catch (Exception ex) {
                removeBoardSubscriber(roundId, emitter);
            }
        }
    }

    /**
     * Direct broadcast helper for student updates.
     */
    public void sendToStudent(Long studentId, LiveScheduleEvent event) {
        List<SseEmitter> emitters = studentSubscribers.get(studentId);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event()
                    .name(event.eventType())
                    .data(event));
            } catch (Exception ex) {
                removeStudentSubscriber(studentId, emitter);
            }
        }
    }

    /**
     * Heartbeat ping scheduled every 15 seconds to keep SSE connections alive and purge stale emitters.
     */
    @Scheduled(fixedRate = 15000)
    public void sendHeartbeat() {
        Map<String, Object> pingData = Map.of("type", "PING", "timestamp", System.currentTimeMillis());

        // Board heartbeat
        boardSubscribers.forEach((roundId, emitters) -> {
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event().name("ping").data(pingData));
                } catch (Exception e) {
                    removeBoardSubscriber(roundId, emitter);
                }
            }
        });

        // Student heartbeat
        studentSubscribers.forEach((studentId, emitters) -> {
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event().name("ping").data(pingData));
                } catch (Exception e) {
                    removeStudentSubscriber(studentId, emitter);
                }
            }
        });
    }

    private void removeBoardSubscriber(Long roundId, SseEmitter emitter) {
        List<SseEmitter> list = boardSubscribers.get(roundId);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                boardSubscribers.remove(roundId);
            }
        }
    }

    private void removeStudentSubscriber(Long studentId, SseEmitter emitter) {
        List<SseEmitter> list = studentSubscribers.get(studentId);
        if (list != null) {
            list.remove(emitter);
            if (list.isEmpty()) {
                studentSubscribers.remove(studentId);
            }
        }
    }

    public int getBoardSubscriberCount(Long roundId) {
        List<SseEmitter> list = boardSubscribers.get(roundId);
        return list != null ? list.size() : 0;
    }

    public int getStudentSubscriberCount(Long studentId) {
        List<SseEmitter> list = studentSubscribers.get(studentId);
        return list != null ? list.size() : 0;
    }
}
