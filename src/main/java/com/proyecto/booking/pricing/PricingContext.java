package com.proyecto.booking.pricing;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Lo que las reglas de precio necesitan de una reserva: precio por hora, zona del espacio y franja
 * {@code [startsAt, endsAt)} compuesta por tramos completos de 30 minutos (RN-PRC: se cobra por tramos).
 */
public record PricingContext(long pricePerHour, ZoneId zone, Instant startsAt, Instant endsAt) {

    public static final Duration SLOT = Duration.ofMinutes(30);
    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    public PricingContext {
        if (pricePerHour <= 0) {
            throw new IllegalArgumentException("El precio por hora debe ser mayor que cero");
        }
        if (!endsAt.isAfter(startsAt) || Duration.between(startsAt, endsAt).toMillis() % SLOT.toMillis() != 0) {
            throw new IllegalArgumentException("La franja debe estar formada por tramos completos de 30 minutos");
        }
    }

    public Duration duration() {
        return Duration.between(startsAt, endsAt);
    }

    public int slotCount() {
        return (int) (duration().toMinutes() / SLOT.toMinutes());
    }

    /** RN-PRC-01: precio base de un tramo = precio por hora / 2. Exacto: dividir entre 2 siempre termina. */
    public BigDecimal baseSlotPrice() {
        return BigDecimal.valueOf(pricePerHour).divide(TWO);
    }

    /** Inicio de cada tramo en la hora local del espacio: de ahí salen la hora pico y el fin de semana. */
    public List<ZonedDateTime> slotStarts() {
        List<ZonedDateTime> starts = new ArrayList<>(slotCount());
        for (Instant at = startsAt; at.isBefore(endsAt); at = at.plus(SLOT)) {
            starts.add(at.atZone(zone));
        }
        return starts;
    }
}
