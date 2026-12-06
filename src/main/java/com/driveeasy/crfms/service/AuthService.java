package com.driveeasy.crfms.service;

import com.driveeasy.crfms.domain.interfaces.ICustomerVerification;
import com.driveeasy.crfms.domain.interfaces.Notifier;
import com.driveeasy.crfms.domain.validation.CnicFormat;
import com.driveeasy.crfms.domain.validation.LicenseNumberFormat;
import com.driveeasy.crfms.model.Role;
import com.driveeasy.crfms.model.User;
import com.driveeasy.crfms.repository.UserRepository;
import com.driveeasy.crfms.util.PasswordUtil;
import org.springframework.stereotype.Service;
import java.time.LocalDate;

@Service
public class AuthService implements ICustomerVerification {
    private final UserRepository userRepository;
    private final Notifier notifier;
    private final CnicFormat cnicFormat;
    private final LicenseNumberFormat licenseFormat;

    public AuthService(UserRepository userRepository, Notifier notifier,
                       CnicFormat cnicFormat, LicenseNumberFormat licenseFormat) {
        this.userRepository = userRepository;
        this.notifier = notifier;
        this.cnicFormat = cnicFormat;
        this.licenseFormat = licenseFormat;
    }

    /** Date-of-birth sanity check shared by sign-up and document re-submission. */
    private void validateDates(LocalDate dob, LocalDate licenseExpiry) {
        if (dob == null || licenseExpiry == null) {
            throw new IllegalArgumentException("Date of birth and licence expiry date are required.");
        }
        if (!dob.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Date of birth must be in the past.");
        }
    }

    public User registerCustomer(String fullName, String email, String password, String phone,
                                 String cnic, String licenseNumber, LocalDate dob, LocalDate licenseExpiry) {
        if (email == null || email.isBlank() || password == null || password.length() < 4) {
            throw new IllegalArgumentException("Valid email and password (min 4 chars) are required.");
        }
        if (userRepository.findByEmailIgnoreCase(email.trim()).isPresent()) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        String normalizedCnic = cnicFormat.normalizeAndValidate(cnic);
        String normalizedLicense = licenseFormat.normalizeAndValidate(licenseNumber);
        validateDates(dob, licenseExpiry);
        User u = new User();
        u.setFullName(fullName);
        u.setEmail(email.trim().toLowerCase());
        u.setPassword(PasswordUtil.hash(password));
        u.setPhone(phone);
        u.setRole(Role.CUSTOMER);
        u.setCnic(normalizedCnic);
        u.setLicenseNumber(normalizedLicense);
        u.setDateOfBirth(dob);
        u.setLicenseExpiryDate(licenseExpiry);
        u.setVerificationStatus("PENDING");
        User saved = userRepository.save(u);
        notifier.send(saved, "SYSTEM", "Welcome to DriveEasy Rentals! Upload your CNIC & Driving License for Branch Staff verification.");
        return saved;
    }

    public User login(String email, String password) {
        User user = userRepository.findByEmailIgnoreCase(email != null ? email.trim() : "")
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password."));
        if (!PasswordUtil.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("Invalid email or password.");
        }
        if (!user.isActive()) {
            throw new IllegalArgumentException("This account has been deactivated by Admin.");
        }
        return user;
    }

    public User submitVerificationDocuments(Long userId, String cnic, String licenseNumber,
                                            LocalDate dob, LocalDate licenseExpiry,
                                            String cnicDoc, String licenseDoc) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found."));
        String normalizedCnic = cnicFormat.normalizeAndValidate(cnic);
        String normalizedLicense = licenseFormat.normalizeAndValidate(licenseNumber);
        validateDates(dob, licenseExpiry);
        u.setCnic(normalizedCnic);
        u.setLicenseNumber(normalizedLicense);
        u.setDateOfBirth(dob);
        u.setLicenseExpiryDate(licenseExpiry);
        u.setCnicDocument(cnicDoc);
        u.setLicenseDocument(licenseDoc);
        u.setVerificationStatus("PENDING");
        User saved = userRepository.save(u);
        notifier.send(saved, "SYSTEM", "Verification documents uploaded. Awaiting Branch Staff approval.");
        return saved;
    }

    @Override
    public User updateVerificationStatus(Long customerId, String status, boolean blacklisted) {
        User u = userRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found."));
        u.setVerificationStatus(status);
        u.setBlacklisted(blacklisted);
        User saved = userRepository.save(u);
        String msg = blacklisted
                ? "Your account has been blacklisted by Branch Staff."
                : "Your customer verification status is now: " + status;
        notifier.send(saved, "SYSTEM", msg);
        return saved;
    }
}
