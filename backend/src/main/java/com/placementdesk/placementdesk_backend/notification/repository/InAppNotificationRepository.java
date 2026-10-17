package com.placementdesk.placementdesk_backend.notification.repository;

import com.placementdesk.placementdesk_backend.notification.entity.InAppNotification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface InAppNotificationRepository extends JpaRepository<InAppNotification, Long> {

    Page<InAppNotification> findByRecipientIdOrderByCreatedAtDesc(Long recipientId, Pageable pageable);

    long countByRecipientIdAndStatusIn(Long recipientId, java.util.Collection<String> statuses);

    Optional<InAppNotification> findByIdAndRecipientId(Long id, Long recipientId);

    @Modifying(clearAutomatically = true)
    @Query(
        "UPDATE InAppNotification n " +
        "SET n.status = 'READ', " +
        "    n.readAt = :now, " +
        "    n.updatedAt = :now " +
        "WHERE n.id = :id " +
        "  AND n.recipient.id = :recipientId " +
        "  AND n.status IN ('ACCEPTED', 'DELIVERED')"
    )
    int markAsRead(
        @Param("id") Long id,
        @Param("recipientId") Long recipientId,
        @Param("now") Instant now
    );

    @Modifying(clearAutomatically = true)
    @Query(
        "UPDATE InAppNotification n " +
        "SET n.status = 'ACKNOWLEDGED', " +
        "    n.acknowledgedAt = :now, " +
        "    n.updatedAt = :now " +
        "WHERE n.id = :id " +
        "  AND n.recipient.id = :recipientId " +
        "  AND n.status <> 'ACKNOWLEDGED'"
    )
    int markAsAcknowledged(
        @Param("id") Long id,
        @Param("recipientId") Long recipientId,
        @Param("now") Instant now
    );
    @Modifying(clearAutomatically = true)
    @Query(
        "UPDATE InAppNotification n " +
        "SET n.status = 'DELIVERED', " +
        "    n.updatedAt = :now " +
        "WHERE n.recipient.id = :recipientId " +
        "  AND n.status = 'ACCEPTED'"
    )
    int markDeliveredForRecipient(
        @Param("recipientId") Long recipientId,
        @Param("now") Instant now
    );
}
