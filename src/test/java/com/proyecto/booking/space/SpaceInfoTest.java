package com.proyecto.booking.space;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SpaceInfoTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    @Test
    void unDiaSinRangosEstaCerrado() {
        SpaceInfo space = new SpaceInfo("id", "Sala", 10, 50_000, BOGOTA,
                Map.of(DayOfWeek.MONDAY, List.of(new TimeRange(480, 1200))));

        assertThat(space.rangesOn(DayOfWeek.MONDAY)).hasSize(1);
        assertThat(space.rangesOn(DayOfWeek.TUESDAY)).isEmpty();
    }

    @ParameterizedTest(name = "capacidad {0}, precio {1}")
    @CsvSource({"0, 50000", "-1, 50000", "10, 0", "10, -5"})
    void capacidadYPrecioDebenSerPositivos(int capacidad, long precio) {
        assertThatThrownBy(() -> new SpaceInfo("id", "Sala", capacidad, precio, BOGOTA, Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void capacidadYPrecioMinimosSeAceptan() {
        assertThat(new SpaceInfo("id", "Sala", 1, 1, BOGOTA, Map.of()).capacity()).isEqualTo(1);
    }
}
