package com.proyecto.booking.pricing;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Optional;

/** RN-PRC-02: los tramos entre 18:00 y 22:00 (hora local del espacio) llevan un recargo del 25 %. */
public final class PeakHourSurcharge implements PriceRule {

    public static final String CODE = "PEAK_HOUR";
    static final LocalTime PEAK_START = LocalTime.of(18, 0);
    static final LocalTime PEAK_END = LocalTime.of(22, 0);
    static final BigDecimal RATE = new BigDecimal("0.25");

    @Override
    public Optional<PriceAdjustment> apply(PricingContext context, BigDecimal subtotal) {
        long peakSlots = context.slotStarts().stream()
                .map(start -> start.toLocalTime())
                .filter(time -> !time.isBefore(PEAK_START) && time.isBefore(PEAK_END))
                .count();
        if (peakSlots == 0) {
            return Optional.empty();
        }
        return Optional.of(new PriceAdjustment(CODE, "Recargo hora pico 18:00-22:00 +25% (" + peakSlots + " tramos)",
                context.baseSlotPrice().multiply(BigDecimal.valueOf(peakSlots)).multiply(RATE)));
    }
}
