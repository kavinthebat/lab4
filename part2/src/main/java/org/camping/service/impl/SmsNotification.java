package org.camping.service.impl;
import org.camping.service.NotificationService;
public class SmsNotification implements NotificationService {
    public void send(String recipient,String message) { System.out.printf("[SMS] %s — %s%n",recipient,message); }
}
