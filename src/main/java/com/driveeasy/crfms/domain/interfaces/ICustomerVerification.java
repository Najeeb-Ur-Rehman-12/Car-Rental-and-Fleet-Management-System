package com.driveeasy.crfms.domain.interfaces;

import com.driveeasy.crfms.model.User;

public interface ICustomerVerification {
    User updateVerificationStatus(Long customerId, String status, boolean blacklisted);
}
