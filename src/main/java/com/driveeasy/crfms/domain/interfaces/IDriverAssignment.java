package com.driveeasy.crfms.domain.interfaces;

import com.driveeasy.crfms.model.Booking;

public interface IDriverAssignment {
    Booking assignDriver(Long bookingId, Long driverId);
}
