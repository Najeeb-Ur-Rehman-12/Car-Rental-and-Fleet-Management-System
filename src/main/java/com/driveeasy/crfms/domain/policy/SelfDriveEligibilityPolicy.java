package com.driveeasy.crfms.domain.policy;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.Period;

/**
 * Single source of truth for "may this customer drive the car themselves?".
 * Used at booking time AND again at pickup time (a licence can expire between the two).
 * Rules:
 *  - customer must be at least {@value #MINIMUM_AGE} years old on the rental start date
 *  - driving licence must be present and still valid on the last day of the rental
 */
@Component
public class SelfDriveEligibilityPolicy {
    public static final int MINIMUM_AGE = 21;

    /** @throws IllegalArgumentException with a customer-friendly message when not eligible */
    public void assertEligible(LocalDate dateOfBirth, LocalDate licenseExpiry,
                               LocalDate rentalStart, LocalDate rentalEnd) {
        if (dateOfBirth == null) {
            throw new IllegalArgumentException("Self-drive denied: date of birth is missing from your profile.");
        }
        int age = Period.between(dateOfBirth, rentalStart).getYears();
        if (age < MINIMUM_AGE) {
            throw new IllegalArgumentException("Self-drive denied: customers under " + MINIMUM_AGE
                    + " cannot rent a self-drive vehicle. Please choose 'With Driver'.");
        }
        LocalDate expiry = licenseExpiry;
        if (expiry == null) {
            throw new IllegalArgumentException("Self-drive denied: no driving licence expiry date on your profile.");
        }
        if (expiry.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Self-drive denied: your driving licence expired on " + expiry + ".");
        }
        if (expiry.isBefore(rentalEnd)) {
            throw new IllegalArgumentException("Self-drive denied: your driving licence expires on " + expiry
                    + ", before the rental ends (" + rentalEnd + ").");
        }
    }
}
