package com.proyecto.booking.pricing;

import java.math.BigDecimal;

/** Aporte exacto de una regla (positivo = cargo, negativo = descuento). El redondeo lo hace {@link PriceCalculator}. */
public record PriceAdjustment(String code, String description, BigDecimal amount) {
}
