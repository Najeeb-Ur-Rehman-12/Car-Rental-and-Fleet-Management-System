package com.driveeasy.crfms.service;

import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.repository.*;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class FleetService {
    private final VehicleRepository vehicleRepository;
    private final BranchRepository branchRepository;
    private final VehicleCategoryRepository categoryRepository;
    private final BookingRepository bookingRepository;

    public FleetService(VehicleRepository vehicleRepository, BranchRepository branchRepository,
                        VehicleCategoryRepository categoryRepository, BookingRepository bookingRepository) {
        this.vehicleRepository = vehicleRepository; this.branchRepository = branchRepository;
        this.categoryRepository = categoryRepository; this.bookingRepository = bookingRepository;
    }

    public List<Vehicle> getAllVehicles() { return vehicleRepository.findAll(); }

    public List<Vehicle> getVehiclesByBranch(Long branchId) {
        if (branchId == null) return List.of();
        return vehicleRepository.findByBranchId(branchId);
    }

    public void verifyVehicleBelongsToBranch(Long vehicleId, Long branchId) {
        Vehicle v = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Vehicle not found."));
        if (branchId == null || v.getBranch() == null || !v.getBranch().getId().equals(branchId)) {
            throw new SecurityException("Access denied: you can only manage vehicles in your assigned branch.");
        }
    }

    public Vehicle saveVehicle(Long id, String plate, String makeModel, Long categoryId, Long branchId,
                               double dailyRate, String transmission, double fuelLevel, double mileage,
                               String gpsLocation, String photoUrl, double nextServiceMileage, LocalDate nextServiceDate) {
        Vehicle v = (id != null)
                ? vehicleRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Vehicle not found."))
                : new Vehicle();
        VehicleCategory cat = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new IllegalArgumentException("Category not found."));
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new IllegalArgumentException("Branch not found."));

        v.setNumberPlate(plate);
        v.setMakeModel(makeModel);
        v.setCategory(cat);
        v.setBranch(branch);
        v.setDailyRate(dailyRate > 0 ? dailyRate : cat.getBaseDailyRate());
        v.setTransmission(transmission);
        v.setFuelLevel(fuelLevel);
        v.setMileage(mileage);
        v.setGpsLocation(gpsLocation);
        v.setPhotoUrl(photoUrl);
        if (nextServiceMileage > 0) v.setNextServiceMileage(nextServiceMileage);
        if (nextServiceDate != null) v.setNextServiceDate(nextServiceDate);
        if (id == null) v.setStatus("Available");
        return vehicleRepository.save(v);
    }

    /**
     * Changes only the daily rate of a vehicle. Existing bookings keep the rate they were made at
     * (Booking.agreedDailyRate), so an edit only affects future bookings.
     */
    public Vehicle updateDailyRate(Long vehicleId, double newRate) {
        if (Double.isNaN(newRate) || Double.isInfinite(newRate) || newRate <= 0) {
            throw new IllegalArgumentException("Daily rate must be a positive number.");
        }
        Vehicle v = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Vehicle not found."));
        v.setDailyRate(Math.round(newRate * 100.0) / 100.0);
        return vehicleRepository.save(v);
    }

    public void deleteVehicle(Long id) { vehicleRepository.deleteById(id); }

    public List<Vehicle> searchAvailableVehicles(String city, Long branchId, LocalDate startDate, LocalDate endDate,
                                                 String category, Double maxPrice, String transmission) {
        return vehicleRepository.findAll().stream()
                .filter(v -> !"Under Maintenance".equalsIgnoreCase(v.getStatus()))
                .filter(v -> city == null || city.isBlank() || v.getBranch().getCity().equalsIgnoreCase(city))
                .filter(v -> branchId == null || v.getBranch().getId().equals(branchId))
                .filter(v -> category == null || category.isBlank() || v.getCategory().getName().equalsIgnoreCase(category))
                .filter(v -> maxPrice == null || v.getDailyRate() <= maxPrice)
                .filter(v -> transmission == null || transmission.isBlank() || v.getTransmission().equalsIgnoreCase(transmission))
                .filter(v -> isVehicleFreeForDates(v.getId(), startDate, endDate))
                .collect(Collectors.toList());
    }

    public boolean isVehicleFreeForDates(Long vehicleId, LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) return true;
        List<Booking> active = bookingRepository.findByVehicleIdAndStatusIn(vehicleId, List.of("BOOKED", "PICKED_UP"));
        for (Booking b : active) {
            if (!endDate.isBefore(b.getStartDate()) && !startDate.isAfter(b.getEndDate())) return false;
        }
        return true;
    }
}
