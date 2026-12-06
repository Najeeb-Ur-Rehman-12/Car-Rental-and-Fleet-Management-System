package com.driveeasy.crfms.domain.charge;

public class LateReturnCharge extends Charge {
    private final int lateHours;
    private final double hourlyRate;

    public LateReturnCharge(int lateHours, double hourlyRate) {
        super("LATE_RETURN", "Late Return Fine (" + Math.max(0, lateHours) + " hrs @ $" + String.format("%.2f", hourlyRate) + "/hr)");
        this.lateHours = Math.max(0, lateHours);
        this.hourlyRate = hourlyRate;
    }

    @Override
    public double calculate() { return lateHours * hourlyRate; }
}
