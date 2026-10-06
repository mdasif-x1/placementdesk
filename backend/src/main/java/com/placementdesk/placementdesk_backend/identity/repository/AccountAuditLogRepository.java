package com.placementdesk.placementdesk_backend.identity.repository;

import com.placementdesk.placementdesk_backend.identity.entity.AccountAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccountAuditLogRepository
    extends JpaRepository<AccountAuditLog, Long> {

    List<AccountAuditLog> findByTarget_IdOrderByCreatedAtDesc(Long targetUserId);
}
