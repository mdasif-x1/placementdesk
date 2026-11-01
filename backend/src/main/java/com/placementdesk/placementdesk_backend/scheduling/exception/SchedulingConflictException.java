package com.placementdesk.placementdesk_backend.scheduling.exception;

public class SchedulingConflictException extends RuntimeException {

    private final String conflictType;

    public SchedulingConflictException(String conflictType, String message) {
        super(message);
        this.conflictType = conflictType;
    }

    public String getConflictType() {
        return conflictType;
    }
}
