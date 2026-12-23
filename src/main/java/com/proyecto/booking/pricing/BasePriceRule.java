package com.proyecto.booking.pricing;

import java.math.BigDecimal;
import java.util.Optional;

/** RN-PRC-01: cada tramo de 30 minutos cuesta la mitad del precio por hora. */
public final class BasePriceRule implements PriceRule {

    public static final String CODE = "BASE";

    @Override
    public Optional<PriceAdjustment> apply(PricingContext context, BigDecimal subtotal) {
        int slots = context.slotCount();
        return Optional.of(new PriceAdjustment(CODE, "Tarifa base (" + slots + " tramos de 30 min)",
                context.baseSlotPrice().multiply(BigDecimal.valueOf(slots))));
    }
}
