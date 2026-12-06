package com.driveeasy.crfms.model;

import jakarta.persistence.*;

@Entity
@Table(name = "vehicle_categories")
public class VehicleCategory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String name;
    private double baseDailyRate;
    private double driverDailyFee;
    private double lateFeePerHour;
    private double extraKmRate;
    private double securityDeposit;
    private boolean selfDriveAllowed = true;

    public VehicleCategory() {}
    public VehicleCategory(String name, double baseDailyRate, double driverDailyFee,
                           double lateFeePerHour, double extraKmRate, double securityDeposit,
                           boolean selfDriveAllowed) {
        this.name = name; this.baseDailyRate = baseDailyRate; this.driverDailyFee = driverDailyFee;
        this.lateFeePerHour = lateFeePerHour; this.extraKmRate = extraKmRate;
        this.securityDeposit = securityDeposit; this.selfDriveAllowed = selfDriveAllowed;
    }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public double getBaseDailyRate() { return baseDailyRate; }
    public void setBaseDailyRate(double baseDailyRate) { this.baseDailyRate = baseDailyRate; }
    public double getDriverDailyFee() { return driverDailyFee; }
    public void setDriverDailyFee(double driverDailyFee) { this.driverDailyFee = driverDailyFee; }
    public double getLateFeePerHour() { return lateFeePerHour; }
    public void setLateFeePerHour(double lateFeePerHour) { this.lateFeePerHour = lateFeePerHour; }
    public double getExtraKmRate() { return extraKmRate; }
    public void setExtraKmRate(double extraKmRate) { this.extraKmRate = extraKmRate; }
    public double getSecurityDeposit() { return securityDeposit; }
    public void setSecurityDeposit(double securityDeposit) { this.securityDeposit = securityDeposit; }
    public boolean isSelfDriveAllowed() { return selfDriveAllowed; }
    public void setSelfDriveAllowed(boolean selfDriveAllowed) { this.selfDriveAllowed = selfDriveAllowed; }
}
