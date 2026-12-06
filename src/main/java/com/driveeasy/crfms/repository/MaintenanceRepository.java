package com.driveeasy.crfms.repository;
import com.driveeasy.crfms.model.MaintenanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface MaintenanceRepository extends JpaRepository<MaintenanceRecord, Long> {
    List<MaintenanceRecord> findAllByOrderByIdDesc();
    List<MaintenanceRecord> findByVehicleIdOrderByIdDesc(Long vehicleId);
}
