package com.proyecto.booking.web;

import com.proyecto.booking.identity.CallerIdentity;
import com.proyecto.booking.service.QuoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/bookings")
@Tag(name = "Precios")
public class QuoteController {

    private static final String PROBLEM = "application/problem+json";

    private final QuoteService service;

    public QuoteController(QuoteService service) {
        this.service = service;
    }

    @GetMapping("/quote")
    @Operation(summary = "Cotizar una franja (US-BKG-08)",
            description = "Precio exacto de reservar un espacio en una franja, con su desglose, sin reservar. "
                    + "Usa la tarifa vigente del espacio y su zona horaria para la hora pico y el fin de semana "
                    + "(RN-PRC-01 a 04). La franja debe cumplir RN-BKG-01.")
    @ApiResponse(responseCode = "200", description = "Total en COP y desglose (base, recargos, descuento)")
    @ApiResponse(responseCode = "400", description = "Falta algún parámetro o tiene un formato inválido (detalle en `errors`)",
            content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Sin identidad (el gateway no envió X-User-Id y X-User-Role)",
            content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "El espacio no existe o está inactivo",
            content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "La franja incumple RN-BKG-01 (campo `rule`): múltiplos de 30 min, de 30 min a 8 h, mismo día local",
            content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "resource-service no responde: no se asume ninguna tarifa",
            content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    public QuoteResponse quote(CallerIdentity caller, @Valid @ParameterObject QuoteQuery query) {
        return QuoteResponse.of(service.quote(caller, query.spaceId(), query.startsAt(), query.endsAt()));
    }
}
