package com.proyecto.booking.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.proyecto.booking.domain.BusinessRuleException;
import com.proyecto.booking.identity.CallerIdentity;
import com.proyecto.booking.identity.Role;
import com.proyecto.booking.pricing.PriceLine;
import com.proyecto.booking.pricing.PriceQuote;
import com.proyecto.booking.service.QuoteService;
import com.proyecto.booking.service.QuoteService.Quote;
import com.proyecto.booking.space.SpaceInfo;
import com.proyecto.booking.space.SpaceNotFoundException;
import com.proyecto.booking.space.SpaceUnavailableException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(QuoteController.class)
@Import(ApiExceptionHandler.class)
class QuoteControllerTest {

    private static final String PROBLEM = "application/problem+json";
    private static final String USER_ID = "0b9d5c7e-3a4f-4f6e-9a55-2f1c8d7e6a10";
    private static final String SPACE_ID = "5b0f6e0a-1c2d-4e5f-8a9b-0c1d2e3f4a5b";

    @Autowired MockMvc mvc;
    @MockBean QuoteService service;

    private static MockHttpServletRequestBuilder quote(String spaceId, String desde, String hasta) {
        MockHttpServletRequestBuilder request = get("/bookings/quote");
        if (spaceId != null) request.param("spaceId", spaceId);
        if (desde != null) request.param("startsAt", desde);
        if (hasta != null) request.param("endsAt", hasta);
        return request;
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("X-User-Id", USER_ID).header("X-User-Role", "USER")
                .header("X-User-Email", "ana@mail.com"));
    }

    private static Quote sabado() {
        SpaceInfo space = new SpaceInfo(SPACE_ID, "Sala Andes", 10, 50_000, ZoneId.of("America/Bogota"), Map.of());
        return new Quote(space, Instant.parse("2026-01-17T15:00:00Z"), Instant.parse("2026-01-17T19:00:00Z"),
                new PriceQuote(207_000, List.of(new PriceLine("BASE", "Tarifa base (8 tramos de 30 min)", 200_000),
                        new PriceLine("WEEKEND", "Recargo fin de semana +15% (8 tramos)", 30_000),
                        new PriceLine("LONG_BOOKING_DISCOUNT", "Descuento 10% por reservar 4 horas o más", -23_000))));
    }

    @Nested
    class CasoFeliz {

        @Test
        void US_BKG_08_CA1_200ConTotalYDesglose() throws Exception {
            when(service.quote(any(), any(), any(), any())).thenReturn(sabado());

            perform(quote(SPACE_ID, "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.spaceId").value(SPACE_ID))
                    .andExpect(jsonPath("$.spaceName").value("Sala Andes"))
                    .andExpect(jsonPath("$.timezone").value("America/Bogota"))
                    .andExpect(jsonPath("$.startsAt").value("2026-01-17T15:00:00Z"))
                    .andExpect(jsonPath("$.endsAt").value("2026-01-17T19:00:00Z"))
                    .andExpect(jsonPath("$.currency").value("COP"))
                    .andExpect(jsonPath("$.pricePerHour").value(50_000))
                    .andExpect(jsonPath("$.total").value(207_000))
                    .andExpect(jsonPath("$.breakdown.length()").value(3))
                    .andExpect(jsonPath("$.breakdown[0].code").value("BASE"))
                    .andExpect(jsonPath("$.breakdown[0].amount").value(200_000))
                    .andExpect(jsonPath("$.breakdown[2].amount").value(-23_000));
        }

        @Test
        void entregaAlServicioLaIdentidadYLosParametros() throws Exception {
            when(service.quote(any(), any(), any(), any())).thenReturn(sabado());

            perform(quote(SPACE_ID, "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z")).andExpect(status().isOk());

            ArgumentCaptor<CallerIdentity> caller = ArgumentCaptor.forClass(CallerIdentity.class);
            verify(service).quote(caller.capture(), eq(SPACE_ID),
                    eq(Instant.parse("2026-01-17T15:00:00Z")),
                    eq(Instant.parse("2026-01-17T19:00:00Z")));
            assertCaller(caller.getValue());
        }

        private void assertCaller(CallerIdentity caller) {
            assertThat(caller).isEqualTo(
                    new CallerIdentity(UUID.fromString(USER_ID), Role.USER, "ana@mail.com"));
        }

        @Test
        void aceptaLaFechaConDesfaseHorarioYLaNormalizaAUtc() throws Exception {
            when(service.quote(any(), any(), any(), any())).thenReturn(sabado());

            perform(quote(SPACE_ID, "2026-01-17T10:00:00-05:00", "2026-01-17T14:00:00-05:00")).andExpect(status().isOk());

            verify(service).quote(any(), any(), eq(Instant.parse("2026-01-17T15:00:00Z")),
                    eq(Instant.parse("2026-01-17T19:00:00Z")));
        }
    }

    @Nested
    class SinIdentidad {

        @Test
        void sinCabecerasEs401ProblemJsonYNoLlegaAlServicio() throws Exception {
            mvc.perform(quote(SPACE_ID, "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.instance").value("/bookings/quote"));
            verifyNoInteractions(service);
        }

        @Test
        void unRolInvalidoEs401() throws Exception {
            mvc.perform(quote(SPACE_ID, "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z")
                            .header("X-User-Id", USER_ID).header("X-User-Role", "SUPERUSER"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void laIdentidadSeRevisaAntesQueLosParametros() throws Exception {
            mvc.perform(quote(null, null, null)).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class ParametrosInvalidos {

        @Test
        void faltanTodos_400ConUnErrorPorCampo() throws Exception {
            perform(quote(null, null, null))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.errors.spaceId").value("El espacio es obligatorio"))
                    .andExpect(jsonPath("$.errors.startsAt").value("La fecha de inicio es obligatoria"))
                    .andExpect(jsonPath("$.errors.endsAt").value("La fecha de fin es obligatoria"));
            verifyNoInteractions(service);
        }

        @ParameterizedTest(name = "fecha [{0}]")
        @ValueSource(strings = {"mañana", "2026-01-17", "2026-01-17T15:00:00", "17/01/2026 15:00", "2026-13-40T99:00:00Z"})
        void unaFechaMalEscritaEs400ConMensajeEnEspanolYSinEcoDelValor(String fecha) throws Exception {
            perform(quote(SPACE_ID, fecha, "2026-01-17T19:00:00Z"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.startsAt").value(containsString("ISO-8601")))
                    .andExpect(content().string(not(containsString(fecha))));
            verifyNoInteractions(service);
        }

        @ParameterizedTest(name = "spaceId [{0}]")
        @ValueSource(strings = {"", "   ", "../auth", "a/b", "a?b=1", "con espacio", "ñandú"})
        void unIdDeEspacioConCaracteresNoPermitidosEs400(String id) throws Exception {
            perform(quote(id, "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.spaceId").value("El identificador del espacio no es válido"));
            verifyNoInteractions(service);
        }

        @Test
        void unIdDe65CaracteresEs400() throws Exception {
            perform(quote("x".repeat(65), "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.spaceId").exists());
            verifyNoInteractions(service);
        }

        @Test
        void unIdDe64CaracteresSeAcepta() throws Exception {
            when(service.quote(any(), any(), any(), any())).thenReturn(sabado());

            perform(quote("x".repeat(64), "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z")).andExpect(status().isOk());
        }
    }

    @Nested
    class ErroresDelServicio {

        @Test
        void US_BKG_02_CA9_espacioInexistenteEs404() throws Exception {
            when(service.quote(any(), any(), any(), any())).thenThrow(new SpaceNotFoundException("El espacio no existe o no está disponible"));

            perform(quote(SPACE_ID, "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z"))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.detail").value("El espacio no existe o no está disponible"));
        }

        @Test
        void US_BKG_02_CA9_resourceServiceCaidoEs503SinFiltrarDetallesInternos() throws Exception {
            when(service.quote(any(), any(), any(), any())).thenThrow(new SpaceUnavailableException("ConnectException: 10.0.0.5:8082"));

            perform(quote(SPACE_ID, "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(content().string(not(containsString("10.0.0.5"))));
        }

        @Test
        void unaFranjaInvalidaEs422ConElIdDeLaRegla() throws Exception {
            when(service.quote(any(), any(), any(), any()))
                    .thenThrow(new BusinessRuleException("RN-BKG-01", "La duración debe estar entre 30 minutos y 8 horas"));

            perform(quote(SPACE_ID, "2026-01-17T15:00:00Z", "2026-01-18T15:00:00Z"))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.rule").value("RN-BKG-01"))
                    .andExpect(jsonPath("$.detail").value("La duración debe estar entre 30 minutos y 8 horas"));
        }

        @Test
        void unErrorInesperadoEs500ProblemJsonSinFiltrarElMensaje() throws Exception {
            when(service.quote(any(), any(), any(), any())).thenThrow(new IllegalStateException("clave secreta en el mensaje"));

            perform(quote(SPACE_ID, "2026-01-17T15:00:00Z", "2026-01-17T19:00:00Z"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(content().string(not(containsString("secreta"))));
        }
    }

    @Test
    void elMetodoPostNoEstaPermitido_405() throws Exception {
        mvc.perform(post("/bookings/quote").header("X-User-Id", USER_ID).header("X-User-Role", "USER"))
                .andExpect(status().isMethodNotAllowed());
    }
}
