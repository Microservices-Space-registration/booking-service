package com.proyecto.booking.support;

/** JSON de espacios con la forma exacta del contrato §3.6 de resource-service, para servidores falsos. */
public final class TestSpaces {

    /** Lunes a domingo de 08:00 a 22:00 (cubre las franjas de los ejemplos de precio). */
    public static final String SCHEDULE_ALL_WEEK = schedule("08:00", "22:00", "08:00", "22:00", "08:00", "22:00", "08:00", "22:00",
            "08:00", "22:00", "08:00", "22:00", "08:00", "22:00");

    private TestSpaces() {
    }

    /** "Sala Andes": 50.000/h, capacidad 10, America/Bogota, abierta toda la semana. */
    public static String salaAndes(String id) {
        return space(id, "Sala Andes", 10, 50_000, "America/Bogota", "ACTIVE", SCHEDULE_ALL_WEEK);
    }

    public static String space(String id, String name, int capacity, long pricePerHour, String timezone, String status,
            String scheduleJson) {
        return """
                {"id":"%s","name":"%s","type":"MEETING_ROOM","capacity":%d,"pricePerHour":%d,"timezone":"%s",
                 "schedule":%s,"attributes":{"proyector":true,"pizarra":true},"status":"%s"}"""
                .formatted(id, name, capacity, pricePerHour, timezone, scheduleJson, status);
    }

    /** Un solo rango por día, de lunes (índice 0) a domingo; {@code "-"} deja el día cerrado. */
    public static String schedule(String... openCloseByDay) {
        String[] days = {"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"};
        StringBuilder json = new StringBuilder("{");
        for (int i = 0; i < days.length; i++) {
            String open = openCloseByDay[2 * i];
            String close = openCloseByDay[2 * i + 1];
            json.append(i == 0 ? "" : ",").append('"').append(days[i]).append("\":");
            json.append("-".equals(open) ? "[]" : "[{\"open\":\"%s\",\"close\":\"%s\"}]".formatted(open, close));
        }
        return json.append('}').toString();
    }
}
