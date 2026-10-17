package com.placementdesk.placementdesk_backend.companyDrive.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvFormulaSanitizerTest {

    @Test
    void shouldPrependQuoteToEqualsPrefix() {
        assertEquals("'=cmd|' /C calc'!A0", CsvFormulaSanitizer.sanitize("=cmd|' /C calc'!A0"));
        assertEquals("'=1+1", CsvFormulaSanitizer.sanitize("=1+1"));
    }

    @Test
    void shouldPrependQuoteToPlusPrefix() {
        assertEquals("'+12345", CsvFormulaSanitizer.sanitize("+12345"));
        assertEquals("'+@SUM(A1:A10)", CsvFormulaSanitizer.sanitize("+@SUM(A1:A10)"));
    }

    @Test
    void shouldPrependQuoteToMinusPrefix() {
        assertEquals("'-2+3+cmd|' /C calc'!A0", CsvFormulaSanitizer.sanitize("-2+3+cmd|' /C calc'!A0"));
    }

    @Test
    void shouldPrependQuoteToAtPrefix() {
        assertEquals("'@SUM(1,2)", CsvFormulaSanitizer.sanitize("@SUM(1,2)"));
    }

    @Test
    void shouldPrependQuoteToTabPrefix() {
        assertEquals("'\t=cmd", CsvFormulaSanitizer.sanitize("\t=cmd"));
    }

    @Test
    void shouldPrependQuoteToCarriageReturnPrefix() {
        assertEquals("'\r=cmd", CsvFormulaSanitizer.sanitize("\r=cmd"));
    }

    @Test
    void shouldLeaveSafeStringsUnchanged() {
        assertEquals("John Doe", CsvFormulaSanitizer.sanitize("John Doe"));
        assertEquals("CSE", CsvFormulaSanitizer.sanitize("CSE"));
        assertEquals("student@example.com", CsvFormulaSanitizer.sanitize("student@example.com"));
        assertEquals("2026", CsvFormulaSanitizer.sanitize("2026"));
        assertEquals("Google India", CsvFormulaSanitizer.sanitize("Google India"));
    }

    @Test
    void shouldHandleNullAndEmpty() {
        assertEquals("", CsvFormulaSanitizer.sanitize(null));
        assertEquals("", CsvFormulaSanitizer.sanitize(""));
    }
}
