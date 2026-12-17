package org.camping.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record SleepingBag(String name, BigDecimal price, boolean warm) {
    public SleepingBag {
        if (name == null || name.isBlank() || price == null || price.signum() < 0) {
            throw new IllegalArgumentException("Проверьте название и цену спальника");
        }
    }

    public BigDecimal cost() {
        return price.multiply(warm ? new BigDecimal("1.5") : BigDecimal.ONE)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
