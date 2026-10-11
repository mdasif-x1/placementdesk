package com.placementdesk.placementdesk_backend.studentResume.service;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Locale;

@Component
public class ResumeFileValidator {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final byte[] PDF_SIGNATURE = {
        '%', 'P', 'D', 'F', '-'
    };

    public void validate(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Choose a PDF resume to upload");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException(
                "Resume must be 5 MB or smaller"
            );
        }

        if (!PDF_CONTENT_TYPE.equalsIgnoreCase(file.getContentType())) {
            throw new IllegalArgumentException("Resume must be a PDF file");
        }

        String originalFilename = file.getOriginalFilename();

        if (originalFilename == null
            || !originalFilename.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new IllegalArgumentException(
                "Resume filename must end with .pdf"
            );
        }

        byte[] startingBytes;

        try (var inputStream = file.getInputStream()) {
            startingBytes = inputStream.readNBytes(PDF_SIGNATURE.length);
        }

        if (!hasPdfSignature(startingBytes)) {
            throw new IllegalArgumentException(
                "The selected file does not contain a valid PDF signature"
            );
        }
    }

    private boolean hasPdfSignature(byte[] startingBytes) {
        if (startingBytes.length < PDF_SIGNATURE.length) {
            return false;
        }

        for (int index = 0; index < PDF_SIGNATURE.length; index++) {
            if (startingBytes[index] != PDF_SIGNATURE[index]) {
                return false;
            }
        }

        return true;
    }
}
