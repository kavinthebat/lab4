package org.camping.model;

import java.time.LocalDate;
import org.camping.exception.InvalidPromoCodeException;
import org.camping.exception.PromoCodeExpiredException;

public record PromoCode(String code, int percent, LocalDate expirationDate) {
    public PromoCode {
        if (code == null || !code.matches("[A-Za-z0-9_-]+") || percent < 0 || percent > 100 || expirationDate == null) {
            throw new InvalidPromoCodeException("Некорректный промокод, процент скидки или дата");
        }
    }

    public void validateDate() throws PromoCodeExpiredException {
        if (expirationDate.isBefore(LocalDate.now())) {
            throw new PromoCodeExpiredException("Срок промокода " + code + " истёк");
        }
    }
}
