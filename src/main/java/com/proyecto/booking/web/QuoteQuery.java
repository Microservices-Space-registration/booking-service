package com.proyecto.booking.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.Instant;

/** Parámetros de la cotización. El id del espacio solo admite caracteres seguros: se usa en una URL hacia otro servicio. */
public record QuoteQuery(
        @Schema(description = "Id del espacio (resource-service)", example = "5b0f6e0a-1c2d-4e5f-8a9b-0c1d2e3f4a5b")
        @NotNull(message = "El espacio es obligatorio")
        @Pattern(regexp = SpaceIds.PATTERN, message = SpaceIds.MESSAGE) String spaceId,
        @Schema(description = "Inicio de la franja, ISO-8601 en UTC", example = "2026-01-19T15:00:00Z")
        @NotNull(message = "La fecha de inicio es obligatoria") Instant startsAt,
        @Schema(description = "Fin (exclusivo) de la franja, ISO-8601 en UTC", example = "2026-01-19T17:00:00Z")
        @NotNull(message = "La fecha de fin es obligatoria") Instant endsAt) {
}
