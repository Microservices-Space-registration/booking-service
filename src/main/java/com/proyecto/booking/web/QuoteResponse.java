package com.proyecto.booking.web;

import com.proyecto.booking.pricing.PriceLine;
import com.proyecto.booking.service.QuoteService.Quote;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public record QuoteResponse(
        @Schema(example = "5b0f6e0a-1c2d-4e5f-8a9b-0c1d2e3f4a5b") String spaceId,
        @Schema(example = "Sala Andes") String spaceName,
        @Schema(description = "Zona horaria del espacio: decide qué es hora pico y fin de semana", example = "America/Bogota")
        String timezone,
        Instant startsAt,
        Instant endsAt,
        @Schema(example = "COP") String currency,
        @Schema(description = "Tarifa por hora vigente del espacio", example = "50000") long pricePerHour,
        @Schema(description = "Total en COP, redondeado una sola vez al final (HALF_UP)", example = "207000") long total,
        @Schema(description = "Base, recargos y descuento; la suma de los montos es el total") List<Line> breakdown) {

    public record Line(
            @Schema(description = "Código estable de la regla", example = "WEEKEND") String code,
            @Schema(description = "Texto para mostrar", example = "Recargo fin de semana +15% (8 tramos)") String description,
            @Schema(description = "Monto en COP; negativo si es un descuento", example = "30000") long amount) {

        static Line of(PriceLine line) {
            return new Line(line.code(), line.description(), line.amount());
        }
    }

    static QuoteResponse of(Quote quote) {
        return new QuoteResponse(quote.space().id(), quote.space().name(), quote.space().timezone().getId(),
                quote.startsAt(), quote.endsAt(), "COP", quote.space().pricePerHour(), quote.price().total(),
                quote.price().breakdown().stream().map(Line::of).toList());
    }
}
