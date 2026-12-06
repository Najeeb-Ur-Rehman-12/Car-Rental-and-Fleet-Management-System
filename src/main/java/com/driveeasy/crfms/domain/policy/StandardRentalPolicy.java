package com.driveeasy.crfms.domain.policy;

public class StandardRentalPolicy implements SelfDriveRental, DriverRental {
    @Override public boolean canRentSelfDrive() { return true; }
    @Override public boolean canRentWithDriver() { return true; }
}
