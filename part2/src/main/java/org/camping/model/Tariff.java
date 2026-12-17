package org.camping.model;

import java.math.BigDecimal;

public enum Tariff {
    DOUBLE("1"), FAMILY("1.60"), SHELTER("2.30");

    private final BigDecimal factor;

    Tariff(String factor) {
        this.factor = new BigDecimal(factor);
    }

    public BigDecimal price(BigDecimal base) {
        return base.multiply(factor);
    }
}
