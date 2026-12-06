package com.driveeasy.crfms.domain.charge;

public class ExtraMileageCharge extends Charge {
    private final double extraKm;
    private final double ratePerKm;

    public ExtraMileageCharge(double extraKm, double ratePerKm) {
        super("EXTRA_MILEAGE", "Extra Mileage (" + String.format("%.1f", Math.max(0.0, extraKm)) + " km @ $" + String.format("%.2f", ratePerKm) + "/km)");
        this.extraKm = Math.max(0.0, extraKm);
        this.ratePerKm = ratePerKm;
    }

    @Override
    public double calculate() { return extraKm * ratePerKm; }
}
