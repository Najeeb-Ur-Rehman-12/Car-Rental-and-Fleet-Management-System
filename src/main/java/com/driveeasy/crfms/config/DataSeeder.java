package com.driveeasy.crfms.config;

import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.repository.*;
import com.driveeasy.crfms.util.PasswordUtil;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.time.LocalDate;

@Component
public class DataSeeder implements CommandLineRunner {
    private final BranchRepository branchRepo;
    private final VehicleCategoryRepository categoryRepo;
    private final UserRepository userRepo;
    private final VehicleRepository vehicleRepo;
    private final NotificationRepository notificationRepo;

    public DataSeeder(BranchRepository branchRepo, VehicleCategoryRepository categoryRepo,
                      UserRepository userRepo, VehicleRepository vehicleRepo, NotificationRepository notificationRepo) {
        this.branchRepo = branchRepo; this.categoryRepo = categoryRepo;
        this.userRepo = userRepo; this.vehicleRepo = vehicleRepo; this.notificationRepo = notificationRepo;
    }

    @Override
    public void run(String... args) {
        if (branchRepo.count() > 0) return;

        Branch peshawar = branchRepo.save(new Branch("Peshawar Cantt Hub", "Peshawar", "Mall Road, Peshawar Cantt", "091-5271001"));
        Branch islamabad = branchRepo.save(new Branch("Islamabad Blue Area", "Islamabad", "Jinnah Avenue, Blue Area", "051-2274500"));
        Branch lahore = branchRepo.save(new Branch("Lahore Gulberg Center", "Lahore", "Main Boulevard, Gulberg III", "042-35759900"));

        VehicleCategory economy = categoryRepo.save(new VehicleCategory("Economy", 35.0, 20.0, 10.0, 0.30, 150.0, true));
        VehicleCategory sedan = categoryRepo.save(new VehicleCategory("Sedan", 55.0, 25.0, 12.0, 0.40, 200.0, true));
        VehicleCategory suv = categoryRepo.save(new VehicleCategory("SUV", 85.0, 30.0, 18.0, 0.55, 300.0, true));
        VehicleCategory van = categoryRepo.save(new VehicleCategory("Van", 75.0, 28.0, 15.0, 0.50, 250.0, true));
        VehicleCategory luxury = categoryRepo.save(new VehicleCategory("Luxury", 180.0, 45.0, 35.0, 1.00, 500.0, false));

        createSeedUser("System Admin", "admin@driveeasy.com", "admin123", Role.ADMIN, "0300-1111111", peshawar, "APPROVED", LocalDate.of(1995, 5, 10), LocalDate.of(2030, 5, 10));
        createSeedUser("Bilal Ahmad (Staff)", "staff@driveeasy.com", "staff123", Role.BRANCH_STAFF, "0300-2222222", peshawar, "APPROVED", LocalDate.of(1995, 3, 14), LocalDate.of(2029, 3, 14));
        createSeedUser("Zainab Shah (Fleet Mgr)", "fleet@driveeasy.com", "fleet123", Role.FLEET_MANAGER, "0300-3333333", peshawar, "APPROVED", LocalDate.of(1992, 8, 20), LocalDate.of(2029, 8, 20));
        createSeedUser("Tariq Mehmood (Driver)", "driver@driveeasy.com", "driver123", Role.DRIVER, "0300-4444444", peshawar, "APPROVED", LocalDate.of(1990, 1, 12), LocalDate.of(2028, 12, 31));
        createSeedUser("Kamran Afridi (Driver)", "driver2@driveeasy.com", "driver123", Role.DRIVER, "0300-4444445", islamabad, "APPROVED", LocalDate.of(1991, 6, 5), LocalDate.of(2028, 10, 15));

        // Single standard Customer demo account (new customers register via Sign Up and await Staff verification)
        User customer1 = createSeedUser("Ali Khan (Customer)", "customer@driveeasy.com", "cust123", Role.CUSTOMER, "0301-5555555", peshawar, "APPROVED", LocalDate.of(1999, 4, 15), LocalDate.of(2029, 4, 15));
        customer1.setCnic("17301-1234567-1"); customer1.setLicenseNumber("DL-PES-99887");
        customer1.setCnicDocument("ali_cnic_front.jpg"); customer1.setLicenseDocument("ali_license.jpg");
        userRepo.save(customer1);

        seedVehicle("PES-101", "Suzuki Alto VXL", economy, peshawar, 35.0, "Automatic", 95.0, 14200.0, "Peshawar Cantt", "https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?w=400", 20000.0, LocalDate.now().plusMonths(2));
        seedVehicle("PES-202", "Toyota Corolla Altis", sedan, peshawar, 55.0, "Automatic", 90.0, 28500.0, "University Town", "https://images.unsplash.com/photo-1590362891991-f776e747a588?w=400", 30000.0, LocalDate.now().plusMonths(1));
        seedVehicle("PES-303", "Toyota Fortuner Sigma", suv, peshawar, 85.0, "Automatic", 100.0, 19800.0, "Hayatabad", "https://images.unsplash.com/photo-1519641471654-76ce0107ad1b?w=400", 19500.0, LocalDate.now().minusDays(2));
        seedVehicle("PES-505", "Mercedes-Benz E-Class", luxury, peshawar, 180.0, "Automatic", 100.0, 6200.0, "Peshawar Cantt", "https://images.unsplash.com/photo-1563720223185-11003d516935?w=400", 15000.0, LocalDate.now().plusMonths(4));
        seedVehicle("ISB-404", "Honda Civic RS", sedan, islamabad, 60.0, "Automatic", 85.0, 12100.0, "Blue Area", "https://images.unsplash.com/photo-1533473359331-0135ef1b58bf?w=400", 18000.0, LocalDate.now().plusMonths(3));
        seedVehicle("ISB-707", "Toyota HiAce Grand", van, islamabad, 75.0, "Manual", 80.0, 41200.0, "F-7 Markaz", "https://images.unsplash.com/photo-1559416523-140ddc3d238c?w=400", 40000.0, LocalDate.now().minusDays(5));
        seedVehicle("LHR-808", "Kia Sportage AWD", suv, lahore, 90.0, "Automatic", 95.0, 11000.0, "Gulberg III", "https://images.unsplash.com/photo-1503376780353-7e6692767b70?w=400", 16000.0, LocalDate.now().plusMonths(3));

        Notification n = new Notification();
        n.setUser(customer1); n.setType("SYSTEM");
        n.setMessage("Welcome to DriveEasy Rentals! Your CNIC & Driving License are verified. You can book vehicles now.");
        notificationRepo.save(n);
    }

    private User createSeedUser(String name, String email, String pass, Role role, String phone,
                                Branch branch, String verifStatus, LocalDate dob, LocalDate licExpiry) {
        User u = new User();
        u.setFullName(name); u.setEmail(email); u.setPassword(PasswordUtil.hash(pass));
        u.setRole(role); u.setPhone(phone); u.setBranch(branch);
        u.setVerificationStatus(verifStatus); u.setDateOfBirth(dob); u.setLicenseExpiryDate(licExpiry);
        u.setActive(true);
        return userRepo.save(u);
    }

    private void seedVehicle(String plate, String model, VehicleCategory cat, Branch branch, double rate,
                             String trans, double fuel, double mileage, String gps, String photo,
                             double nextServiceKm, LocalDate nextServiceDate) {
        Vehicle v = new Vehicle();
        v.setNumberPlate(plate); v.setMakeModel(model); v.setCategory(cat); v.setBranch(branch);
        v.setDailyRate(rate); v.setTransmission(trans); v.setFuelLevel(fuel); v.setMileage(mileage);
        v.setGpsLocation(gps); v.setPhotoUrl(photo); v.setStatus("Available");
        v.setNextServiceMileage(nextServiceKm); v.setNextServiceDate(nextServiceDate);
        vehicleRepo.save(v);
    }
}
