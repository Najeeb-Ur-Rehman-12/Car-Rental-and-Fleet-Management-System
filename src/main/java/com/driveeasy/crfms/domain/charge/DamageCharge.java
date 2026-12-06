package com.driveeasy.crfms.domain.charge;

public class DamageCharge extends Charge {
    private final double repairCost;

    public DamageCharge(double repairCost, String notes) {
        super("DAMAGE", "Damage Repair (" + (notes == null || notes.isBlank() ? "Inspection damage" : notes) + ")");
        this.repairCost = Math.max(0.0, repairCost);
    }

    @Override
    public double calculate() { return repairCost; }
}
