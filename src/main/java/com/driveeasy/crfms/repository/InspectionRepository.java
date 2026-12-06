package com.driveeasy.crfms.repository;
import com.driveeasy.crfms.model.Inspection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface InspectionRepository extends JpaRepository<Inspection, Long> {
    List<Inspection> findByBookingId(Long bookingId);
    List<Inspection> findAllByOrderByIdDesc();
}
