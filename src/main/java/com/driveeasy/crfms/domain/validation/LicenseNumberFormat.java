package com.driveeasy.crfms.domain.validation;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Driving licence number used by DriveEasy: DL-XXX-NNNNN
 * ("DL", a 3-letter issuing city/region code, and a 4-6 digit serial, separated by dashes),
 * e.g. DL-PES-99887. The pattern is isolated in this single class so it can be changed
 * (or a province-specific format added) without touching any caller.
 */
@Component
public class LicenseNumberFormat implements DocumentNumberFormat {
    private static final Pattern CANONICAL = Pattern.compile("^DL-[A-Z]{3}-\\d{4,6}$");

    @Override
    public String documentName() { return "Driving licence number"; }

    @Override
    public String normalizeAndValidate(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Driving licence number is required (format DL-PES-12345).");
        }
        String compact = raw.toUpperCase().replaceAll("[^A-Z0-9]", "");
        // Re-insert dashes after "DL" and after the 3-letter city code
        String formatted = compact.length() > 5
                ? compact.substring(0, 2) + "-" + compact.substring(2, 5) + "-" + compact.substring(5)
                : compact;
        if (!CANONICAL.matcher(formatted).matches()) {
            throw new IllegalArgumentException(
                    "Driving licence number must look like DL-PES-12345 (DL, 3-letter city code, 4-6 digit number).");
        }
        return formatted;
    }
}
