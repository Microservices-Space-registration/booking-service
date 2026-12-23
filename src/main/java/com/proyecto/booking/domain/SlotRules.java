package com.proyecto.booking.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Reglas puras de la franja pedida (sin Spring ni base de datos). Todas fallan con {@link BusinessRuleException}. */
public final class SlotRules {

    public static final Duration MIN_DURATION = Duration.ofMinutes(30);
    public static final Duration MAX_DURATION = Duration.ofHours(8);
    private static final int GRID_MINUTES = 30;

    private SlotRules() {
    }

    /**
     * RN-BKG-01: {@code [inicio, fin)} en múltiplos de 30 minutos de la hora local del espacio, entre 30 minutos y
     * 8 horas, dentro de un mismo día local.
     */
    public static void validateShape(Instant startsAt, Instant endsAt, ZoneId zone) {
        if (!endsAt.isAfter(startsAt)) {
            throw rule("RN-BKG-01", "La hora de fin debe ser posterior a la de inicio");
        }
        if (!onGrid(startsAt, zone) || !onGrid(endsAt, zone)) {
            throw rule("RN-BKG-01", "El inicio y el fin deben ser múltiplos de 30 minutos");
        }
        Duration duration = Duration.between(startsAt, endsAt);
        if (duration.compareTo(MIN_DURATION) < 0 || duration.compareTo(MAX_DURATION) > 0) {
            throw rule("RN-BKG-01", "La duración debe estar entre 30 minutos y 8 horas");
        }
        // el fin es exclusivo: terminar justo a medianoche sigue siendo el mismo día
        if (!startsAt.atZone(zone).toLocalDate().equals(endsAt.atZone(zone).minusNanos(1).toLocalDate())) {
            throw rule("RN-BKG-01", "La reserva debe empezar y terminar el mismo día (hora local del espacio)");
        }
    }

    private static boolean onGrid(Instant instant, ZoneId zone) {
        ZonedDateTime local = instant.atZone(zone);
        return local.getMinute() % GRID_MINUTES == 0 && local.getSecond() == 0 && local.getNano() == 0;
    }

    private static BusinessRuleException rule(String id, String message) {
        return new BusinessRuleException(id, message);
    }
}
