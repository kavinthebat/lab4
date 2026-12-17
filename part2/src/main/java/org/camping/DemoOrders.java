package org.camping;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import net.datafaker.Faker;
import org.camping.billing.CampingStore;
import org.camping.exception.DuplicateSubscriptionException;
import org.camping.exception.PromoCodeExpiredException;
import org.camping.model.*;

final class DemoOrders {
    static void addMissing(CampingStore store) throws PromoCodeExpiredException {
        Set<String> existing = store.getAllSubscriptions().stream()
                .map(Client::email).collect(Collectors.toSet());
        Faker names = new Faker(Locale.ENGLISH, new Random(7));
        Tariff[] tariffs = Tariff.values();
        BigDecimal balance = BigDecimal.valueOf(50000);
        for (int i = 0; i < 30; i++) {
            String email = "client" + i + "@example.org";
            // Каждому номеру соответствует одно имя даже при частично заполненной базе.
            String owner = names.name().fullName();
            if (existing.contains(email)) continue;

            BigDecimal base = BigDecimal.valueOf(500 + i * 75);
            Tariff tariff = tariffs[i % tariffs.length];
            Tent order;
            if (i % 2 == 0) {
                var personal = new UserTent(owner, base, tariff, balance);
                personal.applyPromo(new PromoCode("CAMP10", 10, LocalDate.of(2099, 12, 31)));
                order = personal;
            } else {
                order = new CorporateTent(owner, base, tariff, balance, 3);
            }
            order.addBag(new SleepingBag("Летний", BigDecimal.valueOf(400), false));
            order.addBag(new SleepingBag("Зимний", BigDecimal.valueOf(400), true));
            String phone = String.format(Locale.ROOT, "+790000000%02d", i);
            try {
                store.registerSubscription(email, phone, order);
            } catch (DuplicateSubscriptionException alreadyAdded) {
                // Второй экземпляр приложения успел зарегистрировать этот адрес.
                continue;
            }
        }
    }
}
