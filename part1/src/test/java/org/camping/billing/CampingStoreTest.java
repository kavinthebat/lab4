package org.camping.billing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.camping.model.*;
import org.camping.exception.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CampingStoreTest {
    private final org.camping.repository.SubscriptionRepository repository = new org.camping.repository.SubscriptionRepository("jdbc:h2:mem:" + java.util.UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
    private final CampingStore store = new CampingStore(repository,(email,message) -> {},(phone,message) -> {});
    @org.junit.jupiter.api.BeforeEach void initializeDatabase() { repository.initDatabase(); }
    private UserTent order(int price) {
        return new UserTent("Анна", BigDecimal.valueOf(price), Tariff.FAMILY, BigDecimal.valueOf(5000));
    }

    @Test void priceIncludesTariffTwoBagsAndPromo() throws Exception {
        UserTent tent = order(1000);
        tent.addBag(new SleepingBag("Летний", BigDecimal.valueOf(400), false));
        tent.addBag(new SleepingBag("Зимний", BigDecimal.valueOf(400), true));
        tent.applyPromo(new PromoCode("CAMP10", 10, LocalDate.now()));

        BigDecimal price = tent.calculateBillingPrice();

        assertEquals(new BigDecimal("2340.00"), price);
    }

    @Test void rejectsNegativePrice() {
        assertThrows(InvalidSubscriptionException.class, () -> order(-1));
    }

    @Test void missingClientCannotPay() {
        assertThrows(SubscriptionNotFoundException.class, () -> store.processPaymentByEmail("absent@example.org"));
    }

    @Test void vipThresholdIsExclusive() throws Exception {
        UserTent expensive = order(101);
        store.registerSubscription("a@example.org", "+79991234567", expensive);
        store.registerSubscription("b@example.org", "+79991234567", order(100));

        List<Tent> vip = store.findVipClients(BigDecimal.valueOf(160));

        assertEquals(List.of(expensive.getOwner()), vip.stream().map(Tent::getOwner).toList());
    }

    @Test void totalsAllRegisteredOrders() throws Exception {
        store.registerSubscription("a@example.org", "+79991234567", order(100));
        store.registerSubscription("b@example.org", "+79991234567", order(250));

        BigDecimal sum = store.calculateTotalRevenue();

        assertEquals(new BigDecimal("560.00"), sum);
    }

    @Test void duplicateEmailKeepsOriginalOrder() throws Exception {
        store.registerSubscription("test@example.org", "+79991234567", order(100));

        assertThrows(DuplicateSubscriptionException.class, () -> store.registerSubscription("TEST@example.org", "+79991234567", order(500)));
        assertEquals(new BigDecimal("160.00"), store.processPaymentByEmail("test@example.org"));
    }

    @Test void expiredPromoRejected() {
        UserTent tent = order(100);
        PromoCode promo = new PromoCode("OLD", 20, LocalDate.now().minusDays(1));

        assertThrows(PromoCodeExpiredException.class, () -> tent.applyPromo(promo));
    }

    @Test void corporateBagsChargedOnce() {
        CorporateTent club = new CorporateTent("Клуб", BigDecimal.valueOf(100), Tariff.FAMILY, BigDecimal.ZERO, 3);
        club.addBag(new SleepingBag("Летний", BigDecimal.TEN, false));

        assertEquals(new BigDecimal("490.00"), club.calculateBillingPrice());
        assertThrows(InsufficientFundsException.class, club::pay);
    }
}

