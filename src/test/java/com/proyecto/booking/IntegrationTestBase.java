package com.proyecto.booking;

import com.proyecto.booking.support.FakeSpaceServer;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Contexto completo contra un PostgreSQL real (Testcontainers) y un resource-service falso (HTTP real).
 * Un solo contenedor y un solo servidor falso para todas las clases.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class IntegrationTestBase {

    protected static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    protected static final FakeSpaceServer SPACES = FakeSpaceServer.start();

    static {
        POSTGRES.start(); // se detiene solo al terminar la JVM (Ryuk)
    }

    @Autowired protected TestRestTemplate http;

    @DynamicPropertySource
    static void propiedades(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("resource-service.url", SPACES::url);
    }

    /** Cabeceras que pondría el gateway tras validar el JWT. */
    protected static HttpHeaders identity(UUID userId, String role, String email) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-User-Id", userId.toString());
        headers.set("X-User-Role", role);
        if (email != null) {
            headers.set("X-User-Email", email);
        }
        return headers;
    }

    protected ResponseEntity<String> get(String path, HttpHeaders headers) {
        return http.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }
}
