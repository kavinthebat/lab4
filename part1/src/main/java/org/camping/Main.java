package org.camping;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import net.datafaker.Faker;
import org.camping.billing.CampingStore;
import org.camping.model.*;
import org.camping.exception.*;
import org.camping.repository.SubscriptionRepository;
import org.camping.service.impl.*;

public class Main {
    public static void main(String[] args) throws Exception {
        var repo = new SubscriptionRepository(SubscriptionRepository.FILE_URL);
        repo.initDatabase();
        var store = new CampingStore(repo,new EmailNotification(),new SmsNotification());
        if (store.getAllSubscriptions().isEmpty()) {
            Faker faker = new Faker(Locale.ENGLISH,new Random(7));
            for (int i=0; i<30; i++) {
                String name = faker.name().fullName();
                BigDecimal base = BigDecimal.valueOf(500 + i * 75);
                BigDecimal balance = BigDecimal.valueOf(50000);
                Tariff tariff = Tariff.values()[i % Tariff.values().length];
                Tent order;
                if (i % 2 == 0) {
                    var user = new UserTent(name,base,tariff,balance);
                    user.applyPromo(new PromoCode("CAMP10",10,LocalDate.now().plusMonths(3)));
                    order = user;
                } else order = new CorporateTent(name,base,tariff,balance,3);
                order.addBag(new SleepingBag("Летний",BigDecimal.valueOf(400),false));
                order.addBag(new SleepingBag("Зимний",BigDecimal.valueOf(400),true));
                store.registerSubscription("client"+i+"@example.org","+790000000"+String.format(Locale.ROOT,"%02d",i),order);
            }
            System.out.println("Создано 30 клиентов. Демонстрация оплаты:");
            store.processPaymentByEmail("client0@example.org");
            store.processPaymentByEmail("client1@example.org");
        } else System.out.println("Заказы прочитаны из файла H2.");
        System.out.println("Клиентов: " + store.getAllSubscriptions().size());
        System.out.println("Стоимость всех заказов: " + store.calculateTotalRevenue());
        store.findVipClients(BigDecimal.valueOf(5000)).forEach(t ->
                System.out.println("VIP: " + t.getOwner() + " — " + t.calculateBillingPrice()));
        try { store.processPaymentByEmail("missing@example.org"); }
        catch (SubscriptionNotFoundException e) { System.out.println(e.getMessage()); }
    }
}
