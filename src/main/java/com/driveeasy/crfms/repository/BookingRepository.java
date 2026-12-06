package com.driveeasy.crfms.repository;
import com.driveeasy.crfms.model.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface BookingRepository extends JpaRepository<Booking, Long> {
    List<Booking> findByCustomerIdOrderByIdDesc(Long customerId);
    List<Booking> findByDriverIdOrderByIdDesc(Long driverId);
    List<Booking> findByVehicleIdAndStatusIn(Long vehicleId, List<String> statuses);
    List<Booking> findAllByOrderByIdDesc();
}
