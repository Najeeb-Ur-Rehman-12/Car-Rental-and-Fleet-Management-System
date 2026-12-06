package com.driveeasy.crfms.domain.policy;

import com.driveeasy.crfms.model.Booking;
import com.driveeasy.crfms.model.Role;
import com.driveeasy.crfms.model.User;
import org.springframework.stereotype.Component;

/**
 * Decides who may read the private documents of a booking (invoice, agreement).
 * Customers: only their own. Drivers: only trips assigned to them.
 * Fleet Managers: only bookings picked up at their branch. Branch Staff and Admin: all.
 */
@Component
public class BookingAccessPolicy {

    public void assertCanView(Booking booking, User actor) {
        if (!canView(booking, actor)) {
            throw new SecurityException("Access denied: this booking does not belong to you.");
        }
    }

    public boolean canView(Booking booking, User actor) {
        if (actor.getRole() == null) return false;
        switch (actor.getRole()) {
            case ADMIN:
            case BRANCH_STAFF:
                return true;
            case CUSTOMER:
                return booking.getCustomer() != null && booking.getCustomer().getId().equals(actor.getId());
            case DRIVER:
                return booking.getDriver() != null && booking.getDriver().getId().equals(actor.getId());
            case FLEET_MANAGER:
                return actor.getBranch() != null && booking.getPickupBranch() != null
                        && booking.getPickupBranch().getId().equals(actor.getBranch().getId());
            default:
                return false;
        }
    }
}
