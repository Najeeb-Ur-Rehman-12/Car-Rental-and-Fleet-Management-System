package com.driveeasy.crfms.domain.policy;

public class LuxuryRentalPolicy implements DriverRental {
    @Override public boolean canRentWithDriver() { return true; }
}
