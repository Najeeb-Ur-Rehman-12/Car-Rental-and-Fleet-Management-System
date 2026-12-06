package com.driveeasy.crfms.domain.charge;

public class TaxCharge extends Charge {
    private final double taxableAmount;
    private final double taxRate;

    public TaxCharge(double taxableAmount, double taxRate) {
        super("TAX", "Service Tax (" + String.format("%.1f", taxRate * 100) + "%)");
        this.taxableAmount = Math.max(0.0, taxableAmount);
        this.taxRate = taxRate;
    }

    @Override
    public double calculate() { return taxableAmount * taxRate; }
}
