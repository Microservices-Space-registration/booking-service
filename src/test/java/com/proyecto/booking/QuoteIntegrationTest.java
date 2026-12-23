package com.proyecto.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.booking.support.FakeSpaceServer;
import com.proyecto.booking.support.TestSpaces;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** US-BKG-08 de extremo a extremo: HTTP real, PostgreSQL real y un resource-service falso con HTTP real. */
class QuoteIntegrationTest extends IntegrationTestBase {

    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpHeaders ana = identity(UUID.randomUUID(), "USER", "ana@mail.com");

    private static String quoteUrl(String spaceId, String desde, String hasta) {
        return "/bookings/quote?spaceId=" + spaceId + "&startsAt=" + desde + "&endsAt=" + hasta;
    }

    private static String newSpace(long pricePerHour) {
        String id = UUID.randomUUID().toString();
        SPACES.ok(id, TestSpaces.space(id, "Sala Andes", 10, pricePerHour, "America/Bogota", "ACTIVE", TestSpaces.SCHEDULE_ALL_WEEK));
        return id;
    }

    private static JsonNode read(ResponseEntity<String> response) throws Exception {
        return JSON.readTree(response.getBody());
    }

    @ParameterizedTest(name = "{0} a {1} cuesta {2}")
    @CsvSource({
            "2026-01-19T15:00:00Z, 2026-01-19T17:00:00Z, 100000", // lunes 10:00-12:00 en Bogotá
            "2026-01-19T23:00:00Z, 2026-01-20T01:00:00Z, 125000", // lunes 18:00-20:00 (hora pico)
            "2026-01-17T15:00:00Z, 2026-01-17T19:00:00Z, 207000"  // sábado 10:00-14:00 (4 h, fin de semana)
    })
    void US_BKG_08_CA2_ejemplosDeLaHistoriaDeExtremoAExtremo(String desde, String hasta, long total) throws Exception {
        String space = newSpace(50_000);

        ResponseEntity<String> response = get(quoteUrl(space, desde, hasta), ana);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(read(response).get("total").asLong()).isEqualTo(total);
    }

    @Test
    void US_BKG_08_CA1_respondeTotalYDesgloseSinCrearNingunaReserva() throws Exception {
        String space = newSpace(50_000);

        JsonNode quote = read(get(quoteUrl(space, "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z"), ana));

        assertThat(quote.get("spaceId").asText()).isEqualTo(space);
        assertThat(quote.get("spaceName").asText()).isEqualTo("Sala Andes");
        assertThat(quote.get("timezone").asText()).isEqualTo("America/Bogota");
        assertThat(quote.get("currency").asText()).isEqualTo("COP");
        assertThat(quote.get("pricePerHour").asLong()).isEqualTo(50_000);
        assertThat(quote.get("total").asLong()).isEqualTo(207_000);
        assertThat(quote.get("breakdown")).hasSize(3);
        assertThat(quote.get("breakdown").get(0).get("code").asText()).isEqualTo("BASE");
        assertThat(quote.get("breakdown").get(0).get("amount").asLong()).isEqualTo(200_000);
        assertThat(quote.get("breakdown").get(1).get("code").asText()).isEqualTo("WEEKEND");
        assertThat(quote.get("breakdown").get(2).get("amount").asLong()).isEqualTo(-23_000);
    }

    @Test
    void laCotizacionUsaLaTarifaVigenteDelEspacio() throws Exception {
        String space = newSpace(50_000);
        String url = quoteUrl(space, "2026-01-19T15:00:00Z", "2026-01-19T17:00:00Z");
        assertThat(read(get(url, ana)).get("total").asLong()).isEqualTo(100_000);

        SPACES.ok(space, TestSpaces.space(space, "Sala Andes", 10, 60_000, "America/Bogota", "ACTIVE", TestSpaces.SCHEDULE_ALL_WEEK));

        assertThat(read(get(url, ana)).get("total").asLong()).isEqualTo(120_000);
    }

    @Test
    void reenviaLaIdentidadDelUsuarioAlServicioDeEspacios() {
        String space = newSpace(50_000);
        SPACES.clearReceived();

        get(quoteUrl(space, "2026-01-19T15:00:00Z", "2026-01-19T17:00:00Z"), ana);

        FakeSpaceServer.Received request = SPACES.received().get(0);
        assertThat(request.rawPath()).isEqualTo("/resources/spaces/" + space);
        assertThat(request.headers()).containsEntry("x-user-id", ana.getFirst("X-User-Id"))
                .containsEntry("x-user-role", "USER").containsEntry("x-user-email", "ana@mail.com");
    }

    @Test
    void sinIdentidadEs401ProblemJsonYNoConsultaElEspacio() throws Exception {
        String space = newSpace(50_000);
        SPACES.clearReceived();

        ResponseEntity<String> response = get(quoteUrl(space, "2026-01-19T15:00:00Z", "2026-01-19T17:00:00Z"), new HttpHeaders());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getHeaders().getContentType().toString()).contains("problem+json");
        assertThat(read(response).get("status").asInt()).isEqualTo(401);
        assertThat(SPACES.received()).isEmpty();
    }

    @Test
    void espacioInexistenteEs404() {
        assertThat(get(quoteUrl(UUID.randomUUID().toString(), "2026-01-19T15:00:00Z", "2026-01-19T17:00:00Z"), ana)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void espacioInactivoEs404() {
        String id = UUID.randomUUID().toString();
        SPACES.ok(id, TestSpaces.space(id, "Sala", 10, 50_000, "America/Bogota", "INACTIVE", TestSpaces.SCHEDULE_ALL_WEEK));

        assertThat(get(quoteUrl(id, "2026-01-19T15:00:00Z", "2026-01-19T17:00:00Z"), ana).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void resourceServiceCaidoEs503ProblemJson() {
        String id = UUID.randomUUID().toString();
        SPACES.status(id, 500, "{\"status\":500}");

        ResponseEntity<String> response = get(quoteUrl(id, "2026-01-19T15:00:00Z", "2026-01-19T17:00:00Z"), ana);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getHeaders().getContentType().toString()).contains("problem+json");
    }

    @Test
    void unaFranjaQueNoEsMultiploDe30MinutosEs422ConLaRegla() throws Exception {
        String space = newSpace(50_000);

        ResponseEntity<String> response = get(quoteUrl(space, "2026-01-19T15:10:00Z", "2026-01-19T17:00:00Z"), ana);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
        assertThat(read(response).get("rule").asText()).isEqualTo("RN-BKG-01");
    }

    @Test
    void parametrosInvalidosSon400ConErroresPorCampo() throws Exception {
        ResponseEntity<String> response = get("/bookings/quote?spaceId=../x", ana);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getContentType().toString()).contains("problem+json");
        JsonNode errors = read(response).get("errors");
        assertThat(errors.fieldNames()).toIterable().containsExactlyInAnyOrder("spaceId", "startsAt", "endsAt");
    }

    @Test
    void unaFechaIlegibleEs400ConElCampoYSinEcoDelValor() throws Exception {
        ResponseEntity<String> response = get("/bookings/quote?spaceId=abc&startsAt=ayer&endsAt=2026-01-19T17:00:00Z", ana);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(read(response).get("errors").get("startsAt").asText()).contains("ISO-8601");
        assertThat(response.getBody()).doesNotContain("ayer");
    }

    @Test
    void elIdDelEspacioNoPuedeSalirseDeLaRutaDelServicioDeEspacios() {
        SPACES.clearReceived();

        // %2F decodificado sería "/": el patrón del id lo rechaza antes de llamar a otro servicio
        ResponseEntity<String> response = get(quoteUrl("..%2F..%2Fauth", "2026-01-19T15:00:00Z", "2026-01-19T17:00:00Z"), ana);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(SPACES.received()).isEmpty();
    }
}
