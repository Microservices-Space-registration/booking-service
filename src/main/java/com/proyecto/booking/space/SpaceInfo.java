package com.proyecto.booking.space;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * Lo que este servicio necesita de un espacio ACTIVE. {@code schedule} trae los 7 días (vacío = cerrado) en
 * la hora local de {@code timezone}.
 */
public record SpaceInfo(String id, String name, int capacity, long pricePerHour, ZoneId timezone,
        Map<DayOfWeek, List<TimeRange>> schedule) {

    public SpaceInfo {
        if (capacity < 1 || pricePerHour < 1) { // RN-RES-01 y RN-RES-04: un espacio así no puede ser válido
            throw new IllegalArgumentException("Capacidad y precio por hora deben ser positivos");
        }
    }

    public List<TimeRange> rangesOn(DayOfWeek day) {
        return schedule.getOrDefault(day, List.of());
    }
}
