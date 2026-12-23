package com.proyecto.booking.space;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.proyecto.booking.identity.CallerIdentity;
import com.proyecto.booking.identity.CallerIdentityResolver;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Adaptador HTTP de {@link SpaceClient}: {@code GET /resources/spaces/{id}} reenviando la identidad del usuario
 * (contrato §3.6). 404 y espacio no ACTIVE son "no existe"; cualquier otro fallo es "no disponible".
 */
public class HttpSpaceClient implements SpaceClient {

    private static final String NOT_FOUND = "El espacio no existe o no está disponible";

    private final RestClient rest;

    public HttpSpaceClient(RestClient rest) {
        this.rest = rest;
    }

    @Override
    public SpaceInfo getActiveSpace(String spaceId, CallerIdentity caller) {
        SpaceResponse body;
        try {
            body = rest.get()
                    .uri("/resources/spaces/{id}", spaceId)
                    .accept(MediaType.APPLICATION_JSON)
                    .headers(headers -> forwardIdentity(headers, caller))
                    .retrieve()
                    .onStatus(status -> status.value() == 404, (request, response) -> {
                        throw new SpaceNotFoundException(NOT_FOUND);
                    })
                    .body(SpaceResponse.class);
        } catch (RestClientException e) { // incluye 5xx, tiempo agotado, conexión rechazada y JSON roto
            throw new SpaceUnavailableException("resource-service no respondió: " + e.getClass().getSimpleName(), e);
        }
        return toSpaceInfo(body);
    }

    private static void forwardIdentity(HttpHeaders headers, CallerIdentity caller) {
        headers.set(CallerIdentityResolver.USER_ID, caller.userId().toString());
        headers.set(CallerIdentityResolver.USER_ROLE, caller.role().name());
        if (caller.email() != null) {
            headers.set(CallerIdentityResolver.USER_EMAIL, caller.email());
        }
    }

    private static SpaceInfo toSpaceInfo(SpaceResponse r) {
        if (r == null || r.id() == null || r.name() == null || r.capacity() == null || r.pricePerHour() == null
                || r.timezone() == null || r.schedule() == null || r.status() == null) {
            throw new SpaceUnavailableException("resource-service devolvió un espacio incompleto");
        }
        if (!"ACTIVE".equals(r.status())) {
            throw new SpaceNotFoundException(NOT_FOUND);
        }
        try {
            Map<DayOfWeek, List<TimeRange>> schedule = new EnumMap<>(DayOfWeek.class);
            for (DayOfWeek day : DayOfWeek.values()) {
                schedule.put(day, new ArrayList<>());
            }
            r.schedule().forEach((day, ranges) -> {
                for (SpaceResponse.RangeResponse range : ranges) {
                    schedule.get(DayOfWeek.valueOf(day)).add(TimeRange.parse(range.open(), range.close()));
                }
            });
            return new SpaceInfo(r.id(), r.name(), r.capacity(), r.pricePerHour(), ZoneId.of(r.timezone()),
                    Map.copyOf(schedule));
        } catch (RuntimeException e) { // frontera con otro servicio: cualquier dato inesperado es "no disponible"
            throw new SpaceUnavailableException("resource-service devolvió un espacio con datos inválidos", e);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SpaceResponse(String id, String name, Integer capacity, Long pricePerHour, String timezone,
            Map<String, List<RangeResponse>> schedule, String status) {

        @JsonIgnoreProperties(ignoreUnknown = true)
        record RangeResponse(String open, String close) {
        }
    }
}
