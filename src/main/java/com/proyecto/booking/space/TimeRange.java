package com.proyecto.booking.space;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Rango de apertura {@code [open, close)} en minutos desde la medianoche local del espacio (RN-RES-03). */
public record TimeRange(int openMinute, int closeMinute) {

    private static final Pattern HH_MM = Pattern.compile("([01]\\d|2[0-3]):([0-5]\\d)");
    static final int END_OF_DAY = 24 * 60;

    public TimeRange {
        if (openMinute < 0 || closeMinute > END_OF_DAY || openMinute >= closeMinute) {
            throw new IllegalArgumentException("Rango de apertura inválido: " + openMinute + "-" + closeMinute);
        }
    }

    /** Lee "HH:mm"; el cierre admite "24:00" (fin del día) porque {@code LocalTime} no puede representarlo. */
    public static TimeRange parse(String open, String close) {
        return new TimeRange(minutes(open), "24:00".equals(close) ? END_OF_DAY : minutes(close));
    }

    private static int minutes(String hhmm) {
        Matcher m = hhmm == null ? null : HH_MM.matcher(hhmm);
        if (m == null || !m.matches()) {
            throw new IllegalArgumentException("Hora inválida: " + hhmm);
        }
        return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
    }

    /** La franja {@code [from, to)} cabe completa en este rango. */
    public boolean contains(int fromMinute, int toMinute) {
        return openMinute <= fromMinute && toMinute <= closeMinute;
    }
}
