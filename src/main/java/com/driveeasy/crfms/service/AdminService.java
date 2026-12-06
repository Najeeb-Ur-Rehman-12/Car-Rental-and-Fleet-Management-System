package com.driveeasy.crfms.service;

import com.driveeasy.crfms.model.Branch;
import com.driveeasy.crfms.model.Role;
import com.driveeasy.crfms.model.User;
import com.driveeasy.crfms.model.VehicleCategory;
import com.driveeasy.crfms.repository.BranchRepository;
import com.driveeasy.crfms.repository.UserRepository;
import com.driveeasy.crfms.repository.VehicleCategoryRepository;
import com.driveeasy.crfms.util.PasswordUtil;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AdminService {
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final VehicleCategoryRepository categoryRepository;

    public AdminService(BranchRepository branchRepository,
                        UserRepository userRepository,
                        VehicleCategoryRepository categoryRepository) {
        this.branchRepository = branchRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
    }

    public List<Branch> getAllBranches() { return branchRepository.findAll(); }
    public Branch saveBranch(Branch branch) { return branchRepository.save(branch); }
    public void deleteBranch(Long id) { branchRepository.deleteById(id); }
    public List<User> getAllUsers() { return userRepository.findAll(); }

    public List<User> getUsersByBranchForFleetManager(Long branchId) {
        if (branchId == null) return List.of();
        return userRepository.findAll().stream()
                .filter(u -> u.getRole() != Role.ADMIN)
                .filter(u -> u.getBranch() != null && u.getBranch().getId().equals(branchId))
                .collect(Collectors.toList());
    }

    /**
     * Customer accounts can ONLY be created via the public Sign Up page.
     * Admin can create ADMIN, FLEET_MANAGER, BRANCH_STAFF, DRIVER accounts.
     * Fleet Manager can create BRANCH_STAFF and DRIVER accounts for their own branch only.
     */
    public User createUser(User actor, String fullName, String email, String password, String phone, Role targetRole, Long branchId) {
        if (targetRole == Role.CUSTOMER) {
            throw new SecurityException("Customer accounts cannot be created by Admin or Fleet Manager. Customers must register via the Sign Up page.");
        }
        if (actor.getRole() == Role.FLEET_MANAGER) {
            if (targetRole == Role.ADMIN || targetRole == Role.FLEET_MANAGER) {
                throw new SecurityException("Fleet Manager can only create Branch Staff or Driver accounts. Only Admin can create Admin or Fleet Manager accounts.");
            }
            if (actor.getBranch() == null) {
                throw new SecurityException("Fleet Manager is not assigned to any branch.");
            }
            branchId = actor.getBranch().getId();
        }
        if (userRepository.findByEmailIgnoreCase(email.trim()).isPresent()) {
            throw new IllegalArgumentException("Email already exists.");
        }
        User u = new User();
        u.setFullName(fullName);
        u.setEmail(email.trim().toLowerCase());
        u.setPassword(PasswordUtil.hash(password));
        u.setPhone(phone);
        u.setRole(targetRole);
        u.setVerificationStatus("APPROVED");
        u.setDateOfBirth(LocalDate.of(1996, 1, 1));
        u.setLicenseExpiryDate(LocalDate.now().plusYears(3));
        u.setActive(true);
        if (branchId != null) {
            branchRepository.findById(branchId).ifPresent(u::setBranch);
        }
        return userRepository.save(u);
    }

    public User toggleUserActive(Long userId) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found."));
        u.setActive(!u.isActive());
        return userRepository.save(u);
    }

    public List<VehicleCategory> getAllCategories() { return categoryRepository.findAll(); }
    public VehicleCategory saveCategory(VehicleCategory category) {
        if (category.getName() == null || category.getName().isBlank()) {
            throw new IllegalArgumentException("Category name is required.");
        }
        if (category.getBaseDailyRate() <= 0) {
            throw new IllegalArgumentException("Base daily rate must be greater than zero.");
        }
        if (category.getDriverDailyFee() < 0 || category.getLateFeePerHour() < 0
                || category.getExtraKmRate() < 0 || category.getSecurityDeposit() < 0) {
            throw new IllegalArgumentException("Fees, rates and deposit cannot be negative.");
        }
        category.setName(category.getName().trim());
        return categoryRepository.save(category);
    }
}
