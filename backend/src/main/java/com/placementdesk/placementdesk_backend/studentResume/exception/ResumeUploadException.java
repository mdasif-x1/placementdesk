package com.placementdesk.placementdesk_backend.studentResume.exception;

public class ResumeUploadException extends RuntimeException {

    public ResumeUploadException(String message) {
        super(message);
    }

    public ResumeUploadException(String message, Throwable cause) {
        super(message, cause);
    }
}

