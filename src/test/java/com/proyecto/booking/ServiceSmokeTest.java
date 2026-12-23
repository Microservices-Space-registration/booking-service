package com.proyecto.booking;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** El servicio arranca contra PostgreSQL, expone solo `health` y publica su OpenAPI. */
class ServiceSmokeTest extends IntegrationTestBase {

    @Test
    void arrancaYElHealthEstaUp() {
        ResponseEntity<String> health = http.getForEntity("/actuator/health", String.class);

        assertThat(health.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(health.getBody()).contains("\"UP\"");
    }

    @Test
    void soloElHealthEstaExpuesto() {
        assertThat(http.getForEntity("/actuator/env", String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(http.getForEntity("/actuator/beans", String.class).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void OpenAPI_documentaLaCotizacionConTodosSusCodigosYElEsquemaBearer() throws Exception {
        JsonNode docs = new ObjectMapper().readTree(http.getForObject("/v3/api-docs", String.class));

        JsonNode responses = docs.at("/paths/~1bookings~1quote/get/responses");
        assertThat(responses.fieldNames()).toIterable().containsExactlyInAnyOrder("200", "400", "401", "404", "422", "503");
        assertThat(responses.at("/404/content").fieldNames()).toIterable().contains("application/problem+json");
        assertThat(docs.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
        assertThat(docs.at("/paths/~1bookings~1quote/get/parameters").findValuesAsText("name"))
                .containsExactlyInAnyOrder("spaceId", "startsAt", "endsAt"); // la identidad no es un parámetro
    }

    @Test
    void swaggerUiEstaDisponible() {
        ResponseEntity<String> ui = http.getForEntity("/swagger-ui/index.html", String.class);

        assertThat(ui.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ui.getBody()).contains("Swagger UI");
    }
}
