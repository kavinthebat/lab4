package org.camping.repository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.camping.model.*;
import org.camping.exception.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SubscriptionRepositoryTest {
    @Test void savesAndRestoresCompleteOrderAndBalance() throws Exception {
        String url = "jdbc:h2:mem:"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1";
        var writer = new SubscriptionRepository(url);
        writer.initDatabase();
        var user = new UserTent("Анна",BigDecimal.valueOf(1000),Tariff.FAMILY,BigDecimal.valueOf(3000));
        user.addBag(new SleepingBag("Летний",BigDecimal.valueOf(400),false));
        user.addBag(new SleepingBag("Зимний",BigDecimal.valueOf(400),true));
        user.applyPromo(new PromoCode("CAMP10",10,LocalDate.now().plusDays(1)));
        String email = "anna@example.org";
        writer.save(email,"+79991234567",user);
        var reader = new SubscriptionRepository(url);
        var client = reader.findByEmail(email).orElseThrow();
        var restored = assertInstanceOf(UserTent.class,client.order());
        assertEquals(user.getPromo(),restored.getPromo());
        assertEquals(user.getBags().size(),restored.getBags().size());
        assertEquals("+79991234567",client.phone());
        assertEquals(user.calculateBillingPrice(),restored.calculateBillingPrice());
        assertEquals(new BigDecimal("2340.00"),reader.debit(email).amount());
        assertThrows(InsufficientFundsException.class,()->reader.debit(email));
        assertEquals(new BigDecimal("660.00"),reader.findByEmail(email).orElseThrow().order().getBalance());
    }
}
