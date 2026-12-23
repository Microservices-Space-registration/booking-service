package com.proyecto.booking.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Reglas de precio RN-PRC-01 a 04, sin Spring ni mocks. 2026-01-19 es lunes; el 17 y el 18, sábado y domingo. */
class PriceCalculatorTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final long PRECIO_HORA = 50_000;
    private final PriceCalculator calculator = PriceCalculator.standard();

    private static Instant at(ZoneId zone, String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(zone).toInstant();
    }

    private long total(String desde, String hasta) {
        return total(PRECIO_HORA, BOGOTA, desde, hasta);
    }

    private long total(long precioHora, ZoneId zona, String desde, String hasta) {
        return calculator.quote(precioHora, zona, at(zona, desde), at(zona, hasta)).total();
    }

    @Nested
    class EjemplosDeLaHistoria {

        @ParameterizedTest(name = "{0} a {1} cuesta {2}")
        @CsvSource({
                "2026-01-19T10:00, 2026-01-19T12:00, 100000", // lunes: 4 × 25.000
                "2026-01-19T18:00, 2026-01-19T20:00, 125000", // lunes en hora pico: 4 × 25.000 × 1,25
                "2026-01-17T10:00, 2026-01-17T14:00, 207000"  // sábado, 4 h: 8 × 25.000 × 1,15 − 10 %
        })
        void US_BKG_08_CA2_ejemplosDeCalculo(String desde, String hasta, long esperado) {
            assertThat(total(desde, hasta)).isEqualTo(esperado);
        }

        @Test
        void US_BKG_08_CA1_elDesgloseMuestraBaseRecargoYDescuento() {
            PriceQuote quote = calculator.quote(PRECIO_HORA, BOGOTA, at(BOGOTA, "2026-01-17T10:00"),
                    at(BOGOTA, "2026-01-17T14:00"));

            assertThat(quote.breakdown()).extracting(PriceLine::code, PriceLine::amount).containsExactly(
                    tuple("BASE", 200_000L), tuple("WEEKEND", 30_000L), tuple("LONG_BOOKING_DISCOUNT", -23_000L));
            assertThat(quote.total()).isEqualTo(207_000);
        }

        @Test
        void unaFranjaSinRecargosNiDescuentoSoloTieneLaLineaBase() {
            PriceQuote quote = calculator.quote(PRECIO_HORA, BOGOTA, at(BOGOTA, "2026-01-19T10:00"),
                    at(BOGOTA, "2026-01-19T12:00"));

            assertThat(quote.breakdown()).extracting(PriceLine::code).containsExactly("BASE");
            assertThat(quote.breakdown().get(0).description()).contains("4 tramos");
        }
    }

    @Nested
    class HoraPico {

        @ParameterizedTest(name = "lunes {0} a {1} cuesta {2}")
        @CsvSource({
                "17:00, 17:30, 25000",  // antes de la franja
                "17:30, 18:00, 25000",  // el tramo 17:30 aún no es pico
                "17:30, 18:30, 56250",  // 25.000 + 25.000 × 1,25
                "18:00, 18:30, 31250",  // el tramo 18:00 sí (inicio inclusivo)
                "21:30, 22:00, 31250",  // el último tramo pico
                "21:30, 22:30, 56250",  // 31.250 + 25.000
                "22:00, 22:30, 25000"   // a las 22:00 ya no (fin exclusivo)
        })
        void limitesDeLaFranja(String desde, String hasta, long esperado) {
            assertThat(total("2026-01-19T" + desde, "2026-01-19T" + hasta)).isEqualTo(esperado);
        }

        @Test
        void soloLosTramosPicoLlevanRecargo_unaFranjaMixta() {
            // 17:00-19:00: 2 tramos normales + 2 tramos pico
            assertThat(total("2026-01-19T17:00", "2026-01-19T19:00")).isEqualTo(2 * 25_000 + 2 * 31_250);
        }
    }

    @Nested
    class FinDeSemana {

        @ParameterizedTest(name = "{0} a {1} cuesta {2}")
        @CsvSource({
                "2026-01-16T23:30, 2026-01-17T00:00, 25000", // viernes 23:30: aún no es fin de semana
                "2026-01-17T00:00, 2026-01-17T00:30, 28750", // sábado 00:00 (primer tramo)
                "2026-01-18T23:30, 2026-01-19T00:00, 28750", // domingo 23:30 (último tramo)
                "2026-01-19T00:00, 2026-01-19T00:30, 25000", // lunes 00:00: ya no
                "2026-01-17T12:00, 2026-01-17T12:30, 28750",
                "2026-01-18T12:00, 2026-01-18T12:30, 28750"
        })
        void limitesDelCambioDeDia(String desde, String hasta, long esperado) {
            assertThat(total(desde, hasta)).isEqualTo(esperado);
        }

        @Test
        void sabadoEnHoraPicoSumaAmbosRecargos_40PorCiento() {
            // 25.000 × (1 + 0,25 + 0,15), no 25.000 × 1,25 × 1,15
            assertThat(total("2026-01-17T18:00", "2026-01-17T18:30")).isEqualTo(35_000);
        }
    }

    @Nested
    class DescuentoPorDuracion {

        @ParameterizedTest(name = "lunes {0} a {1} cuesta {2}")
        @CsvSource({
                "10:00, 13:30, 175000", // 3 h 30: sin descuento
                "10:00, 14:00, 180000", // exactamente 4 h: 200.000 − 10 %
                "10:00, 14:30, 202500", // 4 h 30: 225.000 − 10 %
                "08:00, 16:00, 360000"  // 8 h (el máximo): 400.000 − 10 %
        })
        void descuentoDesdeLas4HorasExactas(String desde, String hasta, long esperado) {
            assertThat(total("2026-01-19T" + desde, "2026-01-19T" + hasta)).isEqualTo(esperado);
        }

        @Test
        void elDescuentoSeCalculaSobreElTotalConRecargos() {
            // sábado 18:00-22:00: 8 × 25.000 × 1,40 = 280.000; − 10 % = 252.000
            assertThat(total("2026-01-17T18:00", "2026-01-17T22:00")).isEqualTo(252_000);
        }
    }

    @Nested
    class Redondeo {

        @Test
        void US_BKG_08_CA4_redondeaUnaSolaVezAlFinal_noPorTramo() {
            // 10.001 / 2 = 5.000,5 por tramo: redondear cada tramo daría 10.002; solo el total se redondea
            assertThat(total(10_001, BOGOTA, "2026-01-19T10:00", "2026-01-19T11:00")).isEqualTo(10_001);
        }

        @ParameterizedTest(name = "{0} COP/h por 30 min cuesta {1}")
        @CsvSource({
                "1, 1",   // 0,5 → 1
                "3, 2",   // 1,5 → 2
                "5, 3",   // 2,5 → 3 (HALF_UP; HALF_EVEN daría 2)
                "7, 4",   // 3,5 → 4
                "9, 5"    // 4,5 → 5 (HALF_UP; HALF_EVEN daría 4)
        })
        void mitadSeRedondeaHaciaArriba(long precioHora, long esperado) {
            assertThat(total(precioHora, BOGOTA, "2026-01-19T10:00", "2026-01-19T10:30")).isEqualTo(esperado);
        }

        @Test
        void elDescuentoTambienSeRedondeaUnaSolaVez() {
            // domingo 10:00-14:00 a 25 COP/h: 8 × 12,5 = 100 × 1,15 = 115 × 0,9 = 103,5 → 104
            assertThat(total(25, BOGOTA, "2026-01-18T10:00", "2026-01-18T14:00")).isEqualTo(104);
        }

        @ParameterizedTest(name = "{0} COP/h {1} a {2}")
        @CsvSource({
                "10001, 2026-01-19T10:00, 2026-01-19T11:00",
                "12345, 2026-01-17T18:00, 2026-01-17T22:30",
                "9999, 2026-01-18T00:00, 2026-01-18T08:00",
                "33333, 2026-01-19T17:30, 2026-01-19T22:30"
        })
        void lasLineasDelDesgloseSiempreSumanElTotal(long precioHora, String desde, String hasta) {
            PriceQuote quote = calculator.quote(precioHora, BOGOTA, at(BOGOTA, desde), at(BOGOTA, hasta));

            assertThat(quote.breakdown().stream().mapToLong(PriceLine::amount).sum()).isEqualTo(quote.total());
        }
    }

    @Nested
    class ZonaHorariaDelEspacio {

        @Test
        void elMismoInstanteEsHoraPicoEnBogotaPeroNoEnUtc() {
            Instant desde = Instant.parse("2026-01-19T23:00:00Z"); // lunes 18:00 en Bogotá (UTC-5)
            Instant hasta = Instant.parse("2026-01-20T01:00:00Z");

            assertThat(calculator.quote(PRECIO_HORA, BOGOTA, desde, hasta).total()).isEqualTo(125_000);
            assertThat(calculator.quote(PRECIO_HORA, ZoneId.of("UTC"), desde, hasta).total()).isEqualTo(100_000);
        }

        @Test
        void elFinDeSemanaEmpiezaALaMedianoche_localDelEspacio() {
            // sábado 00:00 en Kolkata (UTC+5:30) es viernes 18:30 en UTC
            Instant desde = Instant.parse("2026-01-16T18:30:00Z");
            Instant hasta = Instant.parse("2026-01-16T19:00:00Z");

            // en Kolkata es sábado 00:00 (fin de semana, no pico); en UTC es viernes 18:30 (pico, no fin de semana)
            assertThat(calculator.quote(PRECIO_HORA, ZoneId.of("Asia/Kolkata"), desde, hasta).total()).isEqualTo(28_750);
            assertThat(calculator.quote(PRECIO_HORA, ZoneId.of("UTC"), desde, hasta).total()).isEqualTo(31_250);
        }

        @ParameterizedTest(name = "lunes {0} (hora local de Nueva York)")
        @ValueSource(strings = {"2026-03-02", "2026-03-09"}) // antes y después del cambio de hora del 8 de marzo
        void lasDieciochoLocalesSonPicoAntesYDespuesDelCambioDeHora(String dia) {
            ZoneId nuevaYork = ZoneId.of("America/New_York");

            assertThat(total(PRECIO_HORA, nuevaYork, dia + "T18:00", dia + "T20:00")).isEqualTo(125_000);
        }

        @Test
        void elCambioDeHoraMueveElInstantePeroNoLaHoraLocal() {
            ZoneId nuevaYork = ZoneId.of("America/New_York");

            assertThat(at(nuevaYork, "2026-03-02T18:00")).isEqualTo(Instant.parse("2026-03-02T23:00:00Z"));
            assertThat(at(nuevaYork, "2026-03-09T18:00")).isEqualTo(Instant.parse("2026-03-09T22:00:00Z"));
        }
    }

    @Nested
    class ReglasIntercambiables {

        @Test
        void sinReglasDeRecargoSoloCobraLaBase() {
            PriceCalculator soloBase = new PriceCalculator(List.of(new BasePriceRule()));

            assertThat(soloBase.quote(PRECIO_HORA, BOGOTA, at(BOGOTA, "2026-01-17T18:00"), at(BOGOTA, "2026-01-17T22:00"))
                    .total()).isEqualTo(200_000);
        }

        @Test
        void unaReglaNuevaSePuedeAgregarSinTocarLasDemas() {
            PriceRule tarifaFija = (context, subtotal) ->
                    Optional.of(new PriceAdjustment("SERVICE_FEE", "Cargo por servicio", BigDecimal.valueOf(1_000)));
            PriceCalculator conCargo = new PriceCalculator(List.of(new BasePriceRule(), tarifaFija));

            PriceQuote quote = conCargo.quote(PRECIO_HORA, BOGOTA, at(BOGOTA, "2026-01-19T10:00"),
                    at(BOGOTA, "2026-01-19T12:00"));

            assertThat(quote.total()).isEqualTo(101_000);
            assertThat(quote.breakdown()).extracting(PriceLine::code).containsExactly("BASE", "SERVICE_FEE");
        }

        @Test
        void unaReglaRecibeElSubtotalExactoDeLasAnteriores() {
            PriceRule mitad = (context, subtotal) ->
                    Optional.of(new PriceAdjustment("HALF", "Mitad", subtotal.negate().divide(BigDecimal.valueOf(2))));
            PriceCalculator calc = new PriceCalculator(List.of(new BasePriceRule(), mitad));

            assertThat(calc.quote(PRECIO_HORA, BOGOTA, at(BOGOTA, "2026-01-19T10:00"), at(BOGOTA, "2026-01-19T12:00"))
                    .total()).isEqualTo(50_000);
        }
    }

    @Nested
    class EntradasInvalidas {

        @ParameterizedTest(name = "precio por hora {0}")
        @ValueSource(longs = {0, -1, -50_000})
        void precioPorHoraNoPositivo(long precio) {
            assertThatThrownBy(() -> total(precio, BOGOTA, "2026-01-19T10:00", "2026-01-19T11:00"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void finIgualOAnteriorAlInicio() {
            assertThatThrownBy(() -> total("2026-01-19T10:00", "2026-01-19T10:00"))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> total("2026-01-19T11:00", "2026-01-19T10:00"))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @ParameterizedTest(name = "{0} minutos no son tramos completos")
        @ValueSource(ints = {1, 29, 31, 45, 61})
        void duracionQueNoEsMultiploDe30Minutos(int minutos) {
            Instant desde = at(BOGOTA, "2026-01-19T10:00");

            assertThatThrownBy(() -> calculator.quote(PRECIO_HORA, BOGOTA, desde, desde.plusSeconds(minutos * 60L)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
