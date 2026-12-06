package com.driveeasy.crfms.model;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "vehicles")
public class Vehicle {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String numberPlate;
    @Column(nullable = false)
    private String makeModel;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "category_id", nullable = false)
    private VehicleCategory category;
    @ManyToOne(fetch = FetchType.EAGER) @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    private double dailyRate;
    private String transmission;
    private double fuelLevel = 100.0;
    private double mileage = 0.0;
    private String gpsLocation;
    private String photoUrl;
    @Column(nullable = false)
    private String status = "Available";
    private double nextServiceMileage = 10000.0;
    private LocalDate nextServiceDate = LocalDate.now().plusMonths(3);

    public Vehicle() {}
    public boolean isServiceDue() {
        return mileage >= nextServiceMileage || (nextServiceDate != null && !LocalDate.now().isBefore(nextServiceDate));
    }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNumberPlate() { return numberPlate; }
    public void setNumberPlate(String numberPlate) { this.numberPlate = numberPlate; }
    public String getMakeModel() { return makeModel; }
    public void setMakeModel(String makeModel) { this.makeModel = makeModel; }
    public VehicleCategory getCategory() { return category; }
    public void setCategory(VehicleCategory category) { this.category = category; }
    public Branch getBranch() { return branch; }
    public void setBranch(Branch branch) { this.branch = branch; }
    public double getDailyRate() { return dailyRate; }
    public void setDailyRate(double dailyRate) { this.dailyRate = dailyRate; }
    public String getTransmission() { return transmission; }
    public void setTransmission(String transmission) { this.transmission = transmission; }
    public double getFuelLevel() { return fuelLevel; }
    public void setFuelLevel(double fuelLevel) { this.fuelLevel = fuelLevel; }
    public double getMileage() { return mileage; }
    public void setMileage(double mileage) { this.mileage = mileage; }
    public String getGpsLocation() { return gpsLocation; }
    public void setGpsLocation(String gpsLocation) { this.gpsLocation = gpsLocation; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public double getNextServiceMileage() { return nextServiceMileage; }
    public void setNextServiceMileage(double nextServiceMileage) { this.nextServiceMileage = nextServiceMileage; }
    public LocalDate getNextServiceDate() { return nextServiceDate; }
    public void setNextServiceDate(LocalDate nextServiceDate) { this.nextServiceDate = nextServiceDate; }
}
