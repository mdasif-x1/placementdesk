package com.placementdesk.placementdesk_backend.companyDrive.service;

import java.util.Set;

public final class CsvFormulaSanitizer {

    private static final Set<Character> DANGEROUS_PREFIXES = Set.of(
        '=', '+', '-', '@', '\t', '\r'
    );

    private CsvFormulaSanitizer() {
    }

    public static String sanitize(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        char firstChar = value.charAt(0);
        if (DANGEROUS_PREFIXES.contains(firstChar)) {
            return "'" + value;
        }
        return value;
    }
}
