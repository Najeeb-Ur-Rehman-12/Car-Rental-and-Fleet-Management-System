package com.driveeasy.crfms.service;

import com.driveeasy.crfms.domain.interfaces.Notifier;
import com.driveeasy.crfms.model.User;
import org.springframework.stereotype.Service;

@Service("emailNotifier")
public class EmailNotifier implements Notifier {
    @Override
    public void send(User recipient, String type, String message) {
        if (recipient == null) return;
        System.out.println("[EmailNotifier -> " + recipient.getEmail() + "] (" + type + ") " + message);
    }
}
