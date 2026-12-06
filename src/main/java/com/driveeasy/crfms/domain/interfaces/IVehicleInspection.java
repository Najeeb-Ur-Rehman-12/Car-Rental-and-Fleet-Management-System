package com.driveeasy.crfms.domain.interfaces;

import com.driveeasy.crfms.model.Inspection;

public interface IVehicleInspection {
    Inspection recordInspection(Long bookingId, String type, double fuelLevel, double odometer, String notes, String photoUrl);
}
