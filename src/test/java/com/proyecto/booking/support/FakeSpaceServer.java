package com.proyecto.booking.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Servidor HTTP real y falso de resource-service (HttpServer del JDK): sirve {@code GET /resources/spaces/{id}}
 * con la respuesta que cada prueba configure, y recuerda las peticiones recibidas. Lo no configurado responde 404.
 */
public final class FakeSpaceServer implements AutoCloseable {

    /** Petición recibida: ruta tal cual llegó (codificada) y cabeceras con el nombre en minúsculas. */
    public record Received(String rawPath, Map<String, String> headers) {
    }

    @FunctionalInterface
    public interface Behavior {
        void handle(HttpExchange exchange) throws Exception;
    }

    private final HttpServer server;
    private final Map<String, Behavior> behaviors = new ConcurrentHashMap<>();
    private final List<Received> received = new CopyOnWriteArrayList<>();

    private FakeSpaceServer(HttpServer server) {
        this.server = server;
    }

    public static FakeSpaceServer start() {
        try {
            HttpServer http = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            FakeSpaceServer fake = new FakeSpaceServer(http);
            http.createContext("/", fake::dispatch);
            http.setExecutor(Executors.newCachedThreadPool()); // una respuesta lenta no debe bloquear a las demás
            http.start();
            return fake;
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo iniciar el servidor falso", e);
        }
    }

    public String url() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    public List<Received> received() {
        return List.copyOf(received);
    }

    public void clearReceived() {
        received.clear();
    }

    /** Configura qué hace el servidor con {@code GET /resources/spaces/{spaceId}}. */
    public void on(String spaceId, Behavior behavior) {
        behaviors.put("/resources/spaces/" + spaceId, behavior);
    }

    public void ok(String spaceId, String json) {
        on(spaceId, exchange -> reply(exchange, 200, json));
    }

    public void status(String spaceId, int status, String body) {
        on(spaceId, exchange -> reply(exchange, status, body));
    }

    public void slow(String spaceId, Duration delay, String json) {
        on(spaceId, exchange -> {
            Thread.sleep(delay.toMillis());
            reply(exchange, 200, json);
        });
    }

    /** Cierra la conexión sin responder, como un proceso que muere a mitad de la petición. */
    public void hangUp(String spaceId) {
        on(spaceId, HttpExchange::close);
    }

    public void forget(String spaceId) {
        behaviors.remove("/resources/spaces/" + spaceId);
    }

    private void dispatch(HttpExchange exchange) throws IOException {
        received.add(new Received(exchange.getRequestURI().getRawPath(), exchange.getRequestHeaders().entrySet().stream()
                .collect(Collectors.toMap(e -> e.getKey().toLowerCase(), e -> e.getValue().get(0), (a, b) -> a))));
        Behavior behavior = behaviors.get(exchange.getRequestURI().getPath());
        try {
            if (behavior == null) {
                reply(exchange, 404, "{\"status\":404,\"title\":\"Not Found\"}");
            } else {
                behavior.handle(exchange);
            }
        } catch (Exception e) {
            exchange.close();
        }
    }

    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", status == 200 ? "application/json" : "application/problem+json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
