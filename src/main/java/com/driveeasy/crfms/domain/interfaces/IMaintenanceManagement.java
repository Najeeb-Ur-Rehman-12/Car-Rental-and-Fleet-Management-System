package com.driveeasy.crfms.domain.interfaces;

import com.driveeasy.crfms.model.MaintenanceRecord;
import java.time.LocalDate;

public interface IMaintenanceManagement {
    MaintenanceRecord scheduleMaintenance(Long vehicleId, String description, LocalDate dueDate, Double dueKm, double cost);
    MaintenanceRecord completeMaintenance(Long recordId);
}
