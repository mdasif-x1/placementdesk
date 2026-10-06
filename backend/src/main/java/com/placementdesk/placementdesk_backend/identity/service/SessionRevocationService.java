package com.placementdesk.placementdesk_backend.identity.service;

import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.stereotype.Service;

@Service
public class SessionRevocationService {

    private final JdbcIndexedSessionRepository sessionRepository;

    public SessionRevocationService(
        JdbcIndexedSessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    public int revokeAllFor(String username) {
        var sessions = sessionRepository.findByPrincipalName(username);

        sessions.keySet().forEach(sessionRepository::deleteById);

        return sessions.size();
    }
}
