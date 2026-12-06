package com.driveeasy.crfms.domain.charge;

public abstract class Charge {
    private final String chargeType;
    private final String description;

    protected Charge(String chargeType, String description) {
        this.chargeType = chargeType;
        this.description = description;
    }

    public abstract double calculate();

    public String getChargeType() { return chargeType; }
    public String getDescription() { return description; }
}
