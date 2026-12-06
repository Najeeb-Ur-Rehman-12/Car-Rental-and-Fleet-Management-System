package com.driveeasy.crfms.domain.charge;

public class FuelCharge extends Charge {
    private final double shortfallPercent;
    private final double ratePerPercent;

    public FuelCharge(double shortfallPercent, double ratePerPercent) {
        super("FUEL_SHORTFALL", "Fuel Shortfall (" + String.format("%.1f", Math.max(0.0, shortfallPercent)) + "% @ $" + String.format("%.2f", ratePerPercent) + "/%)");
        this.shortfallPercent = Math.max(0.0, shortfallPercent);
        this.ratePerPercent = ratePerPercent;
    }

    @Override
    public double calculate() { return shortfallPercent * ratePerPercent; }
}
