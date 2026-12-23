package com.proyecto.booking.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Aplica las reglas de precio en orden (RN-PRC-01..04). Los montos se acumulan en {@link BigDecimal} exacto y
 * solo se redondea al peso entero, {@code HALF_UP}, el total final: RN-PRC-04.
 */
public final class PriceCalculator {

    private final List<PriceRule> rules;

    /** El orden importa: el descuento se calcula sobre lo acumulado por las reglas anteriores. */
    public PriceCalculator(List<PriceRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public static PriceCalculator standard() {
        return new PriceCalculator(List.of(new BasePriceRule(), new PeakHourSurcharge(), new WeekendSurcharge(),
                new LongBookingDiscount()));
    }

    public PriceQuote quote(long pricePerHour, ZoneId zone, Instant startsAt, Instant endsAt) {
        PricingContext context = new PricingContext(pricePerHour, zone, startsAt, endsAt);
        BigDecimal exact = BigDecimal.ZERO;
        long shown = 0;
        List<PriceLine> lines = new ArrayList<>();
        for (PriceRule rule : rules) {
            Optional<PriceAdjustment> adjustment = rule.apply(context, exact);
            if (adjustment.isEmpty()) {
                continue;
            }
            exact = exact.add(adjustment.get().amount());
            // Cada línea es la diferencia entre el subtotal redondeado de ahora y el anterior: así las líneas
            // suman exactamente el total y el redondeo se hace sobre montos exactos, nunca línea por línea.
            long rounded = round(exact);
            lines.add(new PriceLine(adjustment.get().code(), adjustment.get().description(), rounded - shown));
            shown = rounded;
        }
        return new PriceQuote(shown, List.copyOf(lines));
    }

    private static long round(BigDecimal amount) {
        return amount.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
