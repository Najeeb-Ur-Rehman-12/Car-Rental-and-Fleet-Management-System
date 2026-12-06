package com.driveeasy.crfms.util;

import com.driveeasy.crfms.model.Role;
import com.driveeasy.crfms.model.User;
import com.driveeasy.crfms.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Enforces session-based authentication and role-based authorization on backend endpoints.
 */
@Component
public class RoleGuard {
    public static final String SESSION_USER_ID = "DRIVEEASY_USER_ID";
    private final UserRepository userRepository;

    public RoleGuard(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User requireAuthenticated(HttpSession session) {
        Object idObj = session.getAttribute(SESSION_USER_ID);
        if (idObj == null) {
            throw new SecurityException("Authentication required. Please sign in.");
        }
        Long userId = (Long) idObj;
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new SecurityException("Session invalid. Please sign in again."));
        if (!user.isActive()) {
            session.invalidate();
            throw new SecurityException("Your account is deactivated.");
        }
        return user;
    }

    public User requireRoles(HttpSession session, Role... allowedRoles) {
        User user = requireAuthenticated(session);
        boolean permitted = Arrays.stream(allowedRoles).anyMatch(r -> r == user.getRole());
        if (!permitted) {
            throw new SecurityException("Access denied for role " + user.getRole() + ".");
        }
        return user;
    }
}
