package com.driveeasy.crfms.repository;
import com.driveeasy.crfms.model.RentalAgreement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface RentalAgreementRepository extends JpaRepository<RentalAgreement, Long> {
    Optional<RentalAgreement> findByBookingId(Long bookingId);
}
