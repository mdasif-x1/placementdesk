package com.placementdesk.placementdesk_backend.notification.repository;

import com.placementdesk.placementdesk_backend.notification.entity.EmailJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface EmailJobRepository
    extends JpaRepository<EmailJob, Long> {

    List<EmailJob>
    findTop50ByStatusInAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(
        Collection<String> statuses,
        Instant currentTime
    );
}
