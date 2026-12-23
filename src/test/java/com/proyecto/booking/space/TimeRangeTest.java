package com.proyecto.booking.space;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class TimeRangeTest {

    @Test
    void leeHorasEnFormatoHHmm() {
        assertThat(TimeRange.parse("08:00", "20:30")).isEqualTo(new TimeRange(480, 1230));
    }

    @Test
    void elCierreAdmiteLas24() {
        assertThat(TimeRange.parse("00:00", "24:00")).isEqualTo(new TimeRange(0, 1440));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"8:00", "24:00", "25:00", "12:60", "12-30", "ab:cd", " 08:00"})
    void laAperturaDebeSerUnaHoraValida(String apertura) {
        assertThatThrownBy(() -> TimeRange.parse(apertura, "20:00")).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"24:30", "20:0", "99:99"})
    void elCierreDebeSerUnaHoraValida(String cierre) {
        assertThatThrownBy(() -> TimeRange.parse("08:00", cierre)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void elRangoDebeTenerDuracionPositiva() {
        assertThatThrownBy(() -> TimeRange.parse("10:00", "10:00")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TimeRange.parse("12:00", "10:00")).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "[08:00, 20:00) contiene {0} a {1}: {2}")
    @CsvSource({
            "480, 1200, true",   // el rango completo
            "480, 510, true",    // primer tramo
            "1170, 1200, true",  // último tramo
            "450, 480, false",   // termina justo al abrir
            "1200, 1230, false", // empieza justo al cerrar
            "450, 510, false",   // empieza antes de abrir
            "1170, 1230, false"  // termina después de cerrar
    })
    void contieneSoloFranjasCompletas(int desde, int hasta, boolean esperado) {
        assertThat(new TimeRange(480, 1200).contains(desde, hasta)).isEqualTo(esperado);
    }
}
