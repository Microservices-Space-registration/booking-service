package com.proyecto.booking.pricing;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;

/** RN-PRC-03: descuento del 10 % sobre el total si la reserva dura 4 horas o más. Va después de los recargos. */
public final class LongBookingDiscount implements PriceRule {

    public static final String CODE = "LONG_BOOKING_DISCOUNT";
    static final Duration MIN_DURATION = Duration.ofHours(4);
    static final BigDecimal RATE = new BigDecimal("0.10");

    @Override
    public Optional<PriceAdjustment> apply(PricingContext context, BigDecimal subtotal) {
        if (context.duration().compareTo(MIN_DURATION) < 0) {
            return Optional.empty();
        }
        return Optional.of(new PriceAdjustment(CODE, "Descuento 10% por reservar 4 horas o más",
                subtotal.multiply(RATE).negate()));
    }
}
