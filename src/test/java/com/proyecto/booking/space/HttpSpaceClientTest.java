package com.proyecto.booking.space;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.proyecto.booking.config.SpaceClientConfig;
import com.proyecto.booking.identity.CallerIdentity;
import com.proyecto.booking.identity.Role;
import com.proyecto.booking.support.FakeSpaceServer;
import com.proyecto.booking.support.TestSpaces;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** El adaptador HTTP contra un servidor HTTP real y falso: cada fallo del servicio remoto se traduce a 404 o 503. */
class HttpSpaceClientTest {

    private static final UUID USER_ID = UUID.fromString("0b9d5c7e-3a4f-4f6e-9a55-2f1c8d7e6a10");
    private static final CallerIdentity ANA = new CallerIdentity(USER_ID, Role.USER, "ana@mail.com");
    private static final String ID = "5b0f6e0a-1c2d-4e5f-8a9b-0c1d2e3f4a5b";

    private static FakeSpaceServer server;
    private static SpaceClient client;

    private static SpaceClient clientFor(String url) {
        return new SpaceClientConfig().spaceClient(
                new ResourceServiceProperties(url, Duration.ofMillis(500), Duration.ofMillis(400)));
    }

    @BeforeAll
    static void arrancarServidorFalso() {
        server = FakeSpaceServer.start();
        client = clientFor(server.url());
    }

    @AfterAll
    static void detenerServidorFalso() {
        server.close();
    }

    @BeforeEach
    void limpiar() {
        server.clearReceived();
        server.forget(ID);
    }

    @Nested
    class CasoFeliz {

        @Test
        void traduceElEspacioDelContrato() {
            server.ok(ID, TestSpaces.space(ID, "Sala Andes", 10, 50_000, "America/Bogota", "ACTIVE",
                    TestSpaces.schedule("08:00", "20:00", "08:00", "20:00", "08:00", "20:00", "08:00", "20:00", "08:00", "20:00",
                            "-", "-", "-", "-")));

            SpaceInfo space = client.getActiveSpace(ID, ANA);

            assertThat(space.id()).isEqualTo(ID);
            assertThat(space.name()).isEqualTo("Sala Andes");
            assertThat(space.capacity()).isEqualTo(10);
            assertThat(space.pricePerHour()).isEqualTo(50_000);
            assertThat(space.timezone()).isEqualTo(ZoneId.of("America/Bogota"));
            assertThat(space.rangesOn(DayOfWeek.MONDAY)).containsExactly(new TimeRange(8 * 60, 20 * 60));
            assertThat(space.rangesOn(DayOfWeek.SATURDAY)).isEmpty();
            assertThat(space.rangesOn(DayOfWeek.SUNDAY)).isEmpty();
        }

        @Test
        void reenviaLaIdentidadDelUsuarioYPideJson() {
            server.ok(ID, TestSpaces.salaAndes(ID));

            client.getActiveSpace(ID, ANA);

            FakeSpaceServer.Received request = server.received().get(0);
            assertThat(request.rawPath()).isEqualTo("/resources/spaces/" + ID);
            assertThat(request.headers()).containsEntry("x-user-id", USER_ID.toString())
                    .containsEntry("x-user-role", "USER")
                    .containsEntry("x-user-email", "ana@mail.com");
            assertThat(request.headers().get("accept")).contains("application/json");
        }

        @Test
        void sinEmailNoEnviaLaCabeceraDeEmail() {
            server.ok(ID, TestSpaces.salaAndes(ID));

            client.getActiveSpace(ID, new CallerIdentity(USER_ID, Role.ADMIN, null));

            assertThat(server.received().get(0).headers()).containsEntry("x-user-role", "ADMIN")
                    .doesNotContainKey("x-user-email");
        }

        @Test
        void ignoraLosCamposQueNoUsa() {
            server.ok(ID, TestSpaces.salaAndes(ID).replace("\"status\"", "\"campoNuevo\":{\"a\":1},\"status\""));

            assertThat(client.getActiveSpace(ID, ANA).name()).isEqualTo("Sala Andes");
        }

        @Test
        void elCierreAdmiteLas24ComoFinDelDia() {
            server.ok(ID, TestSpaces.space(ID, "Sala", 4, 10_000, "America/Bogota", "ACTIVE",
                    TestSpaces.schedule("00:00", "24:00", "-", "-", "-", "-", "-", "-", "-", "-", "-", "-", "-", "-")));

            assertThat(client.getActiveSpace(ID, ANA).rangesOn(DayOfWeek.MONDAY))
                    .containsExactly(new TimeRange(0, 24 * 60));
        }

        @Test
        void codificaElIdEnLaRuta_noPermiteSalirseDeEllaNiAgregarParametros() {
            String malicioso = "../auth/x?y=1";

            assertThatThrownBy(() -> client.getActiveSpace(malicioso, ANA)).isInstanceOf(SpaceNotFoundException.class);

            assertThat(server.received().get(0).rawPath()).isEqualTo("/resources/spaces/..%2Fauth%2Fx%3Fy%3D1");
        }
    }

    @Nested
    class EspacioInexistente {

        @Test
        void US_BKG_02_CA9_noExisteEs404() {
            server.status(ID, 404, "{\"status\":404}");

            assertThatThrownBy(() -> client.getActiveSpace(ID, ANA)).isInstanceOf(SpaceNotFoundException.class);
        }

        @Test
        void siElServidorNoConoceLaRutaEsNoEncontrado() {
            assertThatThrownBy(() -> client.getActiveSpace("otro-id", ANA)).isInstanceOf(SpaceNotFoundException.class);
        }

        @Test
        void US_BKG_02_CA9_unEspacioInactivoEsNoEncontrado_aunqueElServidorResponda200() {
            server.ok(ID, TestSpaces.space(ID, "Sala", 10, 50_000, "America/Bogota", "INACTIVE", TestSpaces.SCHEDULE_ALL_WEEK));

            assertThatThrownBy(() -> client.getActiveSpace(ID, ANA)).isInstanceOf(SpaceNotFoundException.class);
        }
    }

    @Nested
    class ServicioNoDisponible {

        @ParameterizedTest(name = "responde {0}")
        @ValueSource(ints = {400, 401, 403, 500, 502, 503})
        void US_BKG_02_CA9_cualquierOtroErrorEsNoDisponible(int status) {
            server.status(ID, status, "{\"status\":" + status + "}");

            assertThatThrownBy(() -> client.getActiveSpace(ID, ANA)).isInstanceOf(SpaceUnavailableException.class);
        }

        @Test
        void unaRespuestaLentaSuperaElTiempoDeLecturaYEsNoDisponible() {
            server.slow(ID, Duration.ofMillis(1_500), TestSpaces.salaAndes(ID));
            long inicio = System.nanoTime();

            assertThatThrownBy(() -> client.getActiveSpace(ID, ANA)).isInstanceOf(SpaceUnavailableException.class);

            assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofMillis(1_200));
        }

        @Test
        void unServicioCaidoEsNoDisponible() {
            String urlCaida;
            try (FakeSpaceServer efimero = FakeSpaceServer.start()) {
                urlCaida = efimero.url();
            } // al cerrarse, el puerto queda sin nadie escuchando

            assertThatThrownBy(() -> clientFor(urlCaida).getActiveSpace(ID, ANA))
                    .isInstanceOf(SpaceUnavailableException.class);
        }

        @Test
        void unaConexionCortadaSinRespuestaEsNoDisponible() {
            server.hangUp(ID);

            assertThatThrownBy(() -> client.getActiveSpace(ID, ANA)).isInstanceOf(SpaceUnavailableException.class);
        }

        @ParameterizedTest(name = "cuerpo: {0}")
        @ValueSource(strings = {
                "{\"id\":\"x\",",                     // JSON roto
                "no es json",
                "[]",                                  // tipo equivocado
                "{}",                                  // vacío
                "null",
        })
        void unJsonRotoOIncompletoEsNoDisponible(String cuerpo) {
            server.ok(ID, cuerpo);

            assertThatThrownBy(() -> client.getActiveSpace(ID, ANA)).isInstanceOf(SpaceUnavailableException.class);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {
                "\"capacity\":10|\"capacity\":\"diez\"",                      // tipo equivocado
                "\"capacity\":10|\"capacity\":0",                             // capacidad inválida
                "\"pricePerHour\":50000|\"pricePerHour\":0",                  // precio inválido
                "\"timezone\":\"America/Bogota\"|\"timezone\":\"Marte/Base\"", // zona inexistente
                "\"MONDAY\":[{\"open\":\"08:00\"|\"MONDAY\":[{\"open\":\"25:00\"", // hora imposible
                "\"MONDAY\"|\"LUNES\"",                                       // día desconocido
                "\"status\":\"ACTIVE\"|\"nombre\":\"x\"",                      // falta el estado
        })
        void unEspacioConDatosInvalidosEsNoDisponible(String reemplazo) {
            String[] partes = reemplazo.split("\\|");
            String json = TestSpaces.salaAndes(ID).replace(partes[0], partes[1]);
            assertThat(json).isNotEqualTo(TestSpaces.salaAndes(ID)); // el reemplazo aplicó
            server.ok(ID, json);

            assertThatThrownBy(() -> client.getActiveSpace(ID, ANA)).isInstanceOf(SpaceUnavailableException.class);
        }

        @Test
        void unRangoInvertidoEsNoDisponible() {
            String json = TestSpaces.salaAndes(ID).replace("\"open\":\"08:00\",\"close\":\"22:00\"",
                    "\"open\":\"22:00\",\"close\":\"08:00\"");
            server.ok(ID, json);

            assertThatThrownBy(() -> client.getActiveSpace(ID, ANA)).isInstanceOf(SpaceUnavailableException.class);
        }
    }
}
