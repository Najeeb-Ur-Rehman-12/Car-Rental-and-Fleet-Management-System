package com.driveeasy.crfms.domain.charge;

public class DriverCharge extends Charge {
    private final long days;
    private final double dailyDriverFee;

    public DriverCharge(long days, double dailyDriverFee) {
        super("DRIVER_FEE", "Chauffeur / Driver Charge (" + Math.max(1, days) + " days @ $" + String.format("%.2f", dailyDriverFee) + "/day)");
        this.days = Math.max(1, days);
        this.dailyDriverFee = dailyDriverFee;
    }

    @Override
    public double calculate() { return days * dailyDriverFee; }
}
