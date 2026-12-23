package com.proyecto.booking.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RN-BKG-01: forma de la franja. Las horas de los casos son locales de Bogotá salvo que se indique otra zona. */
class SlotRulesTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    private static Instant at(ZoneId zone, String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(zone).toInstant();
    }

    private static void validate(String desde, String hasta) {
        SlotRules.validateShape(at(BOGOTA, desde), at(BOGOTA, hasta), BOGOTA);
    }

    @Nested
    class Validas {

        @ParameterizedTest(name = "{0} a {1}")
        @CsvSource({
                "2026-01-19T10:00, 2026-01-19T12:00", // caso normal
                "2026-01-19T10:30, 2026-01-19T11:00", // 30 minutos: el mínimo
                "2026-01-19T08:00, 2026-01-19T16:00", // 8 horas: el máximo
                "2026-01-19T23:30, 2026-01-20T00:00", // termina justo a medianoche: sigue siendo el mismo día
                "2026-01-19T00:00, 2026-01-19T00:30"  // empieza a medianoche
        })
        void RN_BKG_01_franjaValida(String desde, String hasta) {
            assertThatCode(() -> validate(desde, hasta)).doesNotThrowAnyException();
        }
    }

    @Nested
    class Invalidas {

        @ParameterizedTest(name = "{0} a {1}: {2}")
        @CsvSource(delimiter = '|', value = {
                "2026-01-19T10:00 | 2026-01-19T10:00 | fin igual al inicio",
                "2026-01-19T11:00 | 2026-01-19T10:00 | fin anterior al inicio",
                "2026-01-19T10:15 | 2026-01-19T11:00 | inicio no múltiplo de 30",
                "2026-01-19T10:00 | 2026-01-19T11:10 | fin no múltiplo de 30",
                "2026-01-19T08:00 | 2026-01-19T16:30 | más de 8 horas",
                "2026-01-19T23:00 | 2026-01-20T00:30 | cruza la medianoche",
                "2026-01-19T22:00 | 2026-01-20T02:00 | cruza la medianoche y dura 4 h",
        })
        void RN_BKG_01_franjaInvalida(String desde, String hasta, String motivo) {
            assertThatThrownBy(() -> validate(desde, hasta)).as(motivo)
                    .isInstanceOfSatisfying(BusinessRuleException.class, e -> assertThat(e.getRule()).isEqualTo("RN-BKG-01"));
        }

        @Test
        void segundosOFraccionesNoSonMultiplosDe30Minutos() {
            Instant inicio = at(BOGOTA, "2026-01-19T10:00").plusSeconds(1);

            assertThatThrownBy(() -> SlotRules.validateShape(inicio, inicio.plusSeconds(3600), BOGOTA))
                    .isInstanceOf(BusinessRuleException.class);
            Instant conNanos = at(BOGOTA, "2026-01-19T10:00").plusNanos(1);
            assertThatThrownBy(() -> SlotRules.validateShape(conNanos, conNanos.plusSeconds(3600), BOGOTA))
                    .isInstanceOf(BusinessRuleException.class);
        }

        @Test
        void losMensajesEstanEnEspanol() {
            assertThatThrownBy(() -> validate("2026-01-19T10:00", "2026-01-19T10:00"))
                    .hasMessage("La hora de fin debe ser posterior a la de inicio");
            assertThatThrownBy(() -> validate("2026-01-19T10:15", "2026-01-19T11:00"))
                    .hasMessage("El inicio y el fin deben ser múltiplos de 30 minutos");
            assertThatThrownBy(() -> validate("2026-01-19T08:00", "2026-01-19T16:30"))
                    .hasMessage("La duración debe estar entre 30 minutos y 8 horas");
            assertThatThrownBy(() -> validate("2026-01-19T23:00", "2026-01-20T00:30"))
                    .hasMessageContaining("mismo día");
        }
    }

    @Nested
    class SegunLaZonaHorariaDelEspacio {

        @Test
        void elMismoParDeInstantesCruzaLaMedianoche_enBogotaPeroNoEnUtc() {
            Instant desde = Instant.parse("2026-01-17T04:00:00Z"); // viernes 23:00 en Bogotá
            Instant hasta = Instant.parse("2026-01-17T06:00:00Z");

            assertThatThrownBy(() -> SlotRules.validateShape(desde, hasta, BOGOTA)).isInstanceOf(BusinessRuleException.class);
            assertThatCode(() -> SlotRules.validateShape(desde, hasta, ZoneId.of("UTC"))).doesNotThrowAnyException();
        }

        @Test
        void losMultiplosDe30SeMidenEnHoraLocal_aunqueLaZonaTengaDesfaseDe45Minutos() {
            ZoneId katmandu = ZoneId.of("Asia/Kathmandu"); // UTC+5:45
            Instant nueveLocal = at(katmandu, "2026-01-19T09:00"); // 03:15 UTC: no alineado en UTC, sí en local

            assertThatCode(() -> SlotRules.validateShape(nueveLocal, nueveLocal.plusSeconds(3600), katmandu))
                    .doesNotThrowAnyException();
            Instant diezUtc = Instant.parse("2026-01-19T10:00:00Z"); // 15:45 local: no alineado
            assertThatThrownBy(() -> SlotRules.validateShape(diezUtc, diezUtc.plusSeconds(3600), katmandu))
                    .isInstanceOf(BusinessRuleException.class);
        }

        @Test
        void laDuracionSeMideEnTiempoTranscurrido_enElDiaQueAdelantaLaHora() {
            ZoneId nuevaYork = ZoneId.of("America/New_York"); // 2026-03-08: a las 02:00 saltan a las 03:00

            // 00:00 a 08:30 locales son 7 h 30 transcurridas: cabe en el máximo de 8 h
            assertThatCode(() -> SlotRules.validateShape(at(nuevaYork, "2026-03-08T00:00"), at(nuevaYork, "2026-03-08T08:30"),
                    nuevaYork)).doesNotThrowAnyException();
        }

        @Test
        void laDuracionSeMideEnTiempoTranscurrido_enElDiaQueRetrasaLaHora() {
            ZoneId nuevaYork = ZoneId.of("America/New_York"); // 2026-11-01: a las 02:00 vuelven a la 01:00

            // 00:00 a 08:00 locales son 9 h transcurridas: excede las 8 h aunque el reloj marque 8
            assertThatThrownBy(() -> SlotRules.validateShape(at(nuevaYork, "2026-11-01T00:00"), at(nuevaYork, "2026-11-01T08:00"),
                    nuevaYork)).isInstanceOf(BusinessRuleException.class);
        }
    }
}
