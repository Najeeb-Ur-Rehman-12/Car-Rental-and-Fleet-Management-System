package com.driveeasy.crfms.service;

import com.driveeasy.crfms.domain.interfaces.Notifier;
import com.driveeasy.crfms.model.User;
import org.springframework.stereotype.Service;

@Service("smsNotifier")
public class SMSNotifier implements Notifier {
    @Override
    public void send(User recipient, String type, String message) {
        if (recipient == null) return;
        System.out.println("[SMSNotifier -> " + recipient.getPhone() + "] (" + type + ") " + message);
    }
}
