package com.driveeasy.crfms.domain.validation;

import org.springframework.stereotype.Component;

/**
 * Pakistan CNIC: 13 digits written as XXXXX-XXXXXXX-X
 * (5 digits province/district code, 7 digits family/serial number, 1 check/gender digit).
 * The first digit is the province/region code and must be 1-8.
 */
@Component
public class CnicFormat implements DocumentNumberFormat {
    private static final int DIGIT_COUNT = 13;

    @Override
    public String documentName() { return "CNIC"; }

    @Override
    public String normalizeAndValidate(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("CNIC is required (format 12345-1234567-1).");
        }
        String compact = raw.replaceAll("[\\s-]", "");
        if (!compact.matches("\\d+")) {
            throw new IllegalArgumentException("CNIC may contain digits only (format 12345-1234567-1).");
        }
        if (compact.length() != DIGIT_COUNT) {
            throw new IllegalArgumentException("CNIC must be exactly " + DIGIT_COUNT
                    + " digits in the format 12345-1234567-1.");
        }
        char region = compact.charAt(0);
        if (region < '1' || region > '8') {
            throw new IllegalArgumentException("CNIC must start with a valid province/region digit (1-8).");
        }
        return compact.substring(0, 5) + "-" + compact.substring(5, 12) + "-" + compact.substring(12);
    }
}
