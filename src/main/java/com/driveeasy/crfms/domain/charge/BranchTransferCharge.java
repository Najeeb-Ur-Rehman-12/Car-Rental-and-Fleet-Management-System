package com.driveeasy.crfms.domain.charge;

public class BranchTransferCharge extends Charge {
    private final double fee;

    public BranchTransferCharge(double fee, String returnBranchName) {
        super("DIFFERENT_BRANCH", "Different Branch Return Fee (" + returnBranchName + ")");
        this.fee = Math.max(0.0, fee);
    }

    @Override
    public double calculate() { return fee; }
}
