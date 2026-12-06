package com.driveeasy.crfms.service;

import com.driveeasy.crfms.domain.interfaces.Notifier;
import com.driveeasy.crfms.model.Notification;
import com.driveeasy.crfms.model.User;
import com.driveeasy.crfms.repository.NotificationRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

@Service
@Primary
public class InAppNotifier implements Notifier {
    private final NotificationRepository notificationRepository;
    public InAppNotifier(NotificationRepository notificationRepository) { this.notificationRepository = notificationRepository; }

    @Override
    public void send(User recipient, String type, String message) {
        if (recipient == null) return;
        Notification n = new Notification();
        n.setUser(recipient); n.setType(type); n.setMessage(message);
        notificationRepository.save(n);
    }
}
