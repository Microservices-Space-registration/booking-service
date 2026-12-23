package com.proyecto.booking.pricing;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.Optional;

/** RN-PRC-02: los tramos de sábado y domingo (día local del espacio) llevan un recargo del 15 %. */
public final class WeekendSurcharge implements PriceRule {

    public static final String CODE = "WEEKEND";
    static final BigDecimal RATE = new BigDecimal("0.15");

    @Override
    public Optional<PriceAdjustment> apply(PricingContext context, BigDecimal subtotal) {
        long weekendSlots = context.slotStarts().stream()
                .map(start -> start.getDayOfWeek())
                .filter(day -> day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY)
                .count();
        if (weekendSlots == 0) {
            return Optional.empty();
        }
        return Optional.of(new PriceAdjustment(CODE, "Recargo fin de semana +15% (" + weekendSlots + " tramos)",
                context.baseSlotPrice().multiply(BigDecimal.valueOf(weekendSlots)).multiply(RATE)));
    }
}
