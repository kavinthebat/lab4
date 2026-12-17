package org.camping.service.impl;

import org.camping.service.NotificationService;

public class EmailNotification implements NotificationService {
    @Override
    public void send(String recipient, String message) {
        System.out.printf("[EMAIL] %s — %s%n", recipient, message);
    }
}
