package org.camping.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.camping.exception.*;

public abstract class Tent {
    @lombok.Getter
    private final String owner;
    @lombok.Getter
    private final Tariff tariff;
    @lombok.Getter private final BigDecimal basePrice;
    private final List<SleepingBag> bags = new ArrayList<>();
    @lombok.Getter private BigDecimal balance;
    public List<SleepingBag> getBags() { return List.copyOf(bags); }

    protected Tent(String owner, BigDecimal basePrice, Tariff tariff, BigDecimal balance) {
        if (owner == null || owner.isBlank() || basePrice == null || money(basePrice).signum() <= 0
                || tariff == null || balance == null || balance.signum() < 0) {
            throw new InvalidSubscriptionException("Проверьте владельца, цену, тариф и баланс");
        }
        this.owner = owner;
        this.basePrice = money(basePrice);
        this.tariff = tariff;
        this.balance = money(balance);
    }

    protected static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public void addBag(SleepingBag bag) {
        if (bag == null) throw new IllegalArgumentException("Выберите спальник");
        bags.add(bag);
    }

    protected BigDecimal equipmentPrice(int tentCount) {
        BigDecimal total = tariff.price(basePrice).multiply(BigDecimal.valueOf(tentCount));
        for (SleepingBag bag : bags) total = total.add(bag.cost());
        return money(total);
    }

    public abstract BigDecimal calculateBillingPrice();

    public void validatePayment() throws PromoCodeExpiredException {
        // У заказа без промокода нет ограничений по дате.
    }

    public BigDecimal pay() throws PromoCodeExpiredException, InsufficientFundsException {
        validatePayment();
        BigDecimal amount = calculateBillingPrice();
        if (balance.compareTo(amount) < 0) throw new InsufficientFundsException("Недостаточно средств: " + owner);
        balance = balance.subtract(amount);
        return amount;
    }
}

