package com.driveeasy.crfms.domain.interfaces;

import com.driveeasy.crfms.model.User;

public interface Notifier {
    void send(User recipient, String type, String message);
}
