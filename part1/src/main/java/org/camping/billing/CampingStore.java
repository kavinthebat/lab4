package org.camping.billing;
import java.math.BigDecimal;
import java.util.*;
import org.camping.model.*;
import org.camping.exception.*;
import org.camping.repository.SubscriptionRepository;
import org.camping.service.NotificationService;

public class CampingStore {
    private final SubscriptionRepository repository;
    private final NotificationService emailService, smsService;
    public CampingStore(SubscriptionRepository repository, NotificationService emailService, NotificationService smsService) {
        this.repository = repository;
        this.emailService = emailService;
        this.smsService = smsService;
    }
    private String key(String email) {
        if (email == null || !email.matches("[^@\\s]+@[^@\\s.]+(?:\\.[^@\\s.]+)+") || email.length()>254)
            throw new InvalidEmailException("Проверьте адрес электронной почты");
        return email.toLowerCase(Locale.ROOT);
    }
    public void registerSubscription(String email, String phone, Tent order) throws DuplicateSubscriptionException, PromoCodeExpiredException {
        String id = key(email);
        if (phone == null || !phone.matches("\\+7[0-9]{10}")) throw new InvalidSubscriptionException("Формат телефона: +79991234567");
        if (order == null) throw new InvalidSubscriptionException("Заказ не указан");
        order.validatePayment();
        repository.save(id,phone,order);
    }
    public BigDecimal processPaymentByEmail(String email) throws SubscriptionNotFoundException, InsufficientFundsException, PromoCodeExpiredException {
        var payment = repository.debit(key(email));
        String message = "Оплачено " + payment.amount() + " руб.";
        emailService.send(payment.email(),message);
        smsService.send(payment.phone(),message);
        return payment.amount();
    }
    public List<Client> getAllSubscriptions() { return repository.findAll(); }
    public List<Tent> findVipClients(BigDecimal minimum) {
        return repository.findAll().stream().map(Client::order).filter(t -> t.calculateBillingPrice().compareTo(minimum) > 0).toList();
    }
    public BigDecimal calculateTotalRevenue() {
        return repository.findAll().stream().map(c -> c.order().calculateBillingPrice()).reduce(BigDecimal.ZERO,BigDecimal::add);
    }
    public long countByTariff(Tariff tariff) {
        return repository.findAll().stream().filter(c -> c.order().getTariff() == tariff).count();
    }
}
