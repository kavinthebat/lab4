package org.camping.model;

import java.math.BigDecimal;
import org.camping.exception.InvalidSubscriptionException;

public class CorporateTent extends Tent {
    @lombok.Getter private final int kits;

    public CorporateTent(String owner, BigDecimal basePrice, Tariff tariff, BigDecimal balance, int kits) {
        super(owner, basePrice, tariff, balance);
        if (kits < 1) throw new InvalidSubscriptionException("Нужен хотя бы один комплект");
        this.kits = kits;
    }

    @Override
    public BigDecimal calculateBillingPrice() {
        return equipmentPrice(kits);
    }
}

