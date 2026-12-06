package com.driveeasy.crfms.domain.validation;

/**
 * Contract for an identity-document number format (CNIC, driving licence, ...).
 * New document types are added by writing a new implementation (Open/Closed Principle);
 * callers depend only on this abstraction (Dependency Inversion Principle).
 */
public interface DocumentNumberFormat {
    /** Human readable name used in error messages, e.g. "CNIC". */
    String documentName();

    /**
     * Cleans the raw input (spaces, missing dashes, lower case) and returns the canonical,
     * dash-separated form.
     *
     * @throws IllegalArgumentException when the value cannot be a valid number of this document type
     */
    String normalizeAndValidate(String raw);
}
