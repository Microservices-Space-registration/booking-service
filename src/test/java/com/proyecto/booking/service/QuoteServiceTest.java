package com.proyecto.booking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.proyecto.booking.domain.BusinessRuleException;
import com.proyecto.booking.identity.CallerIdentity;
import com.proyecto.booking.identity.Role;
import com.proyecto.booking.pricing.PriceCalculator;
import com.proyecto.booking.service.QuoteService.Quote;
import com.proyecto.booking.space.SpaceClient;
import com.proyecto.booking.space.SpaceInfo;
import com.proyecto.booking.space.SpaceNotFoundException;
import com.proyecto.booking.space.SpaceUnavailableException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuoteServiceTest {

    private static final CallerIdentity ANA = new CallerIdentity(UUID.randomUUID(), Role.USER, "ana@mail.com");
    private static final String ID = "sala-andes";
    private static final Instant LUNES_10 = Instant.parse("2026-01-19T15:00:00Z"); // 10:00 en Bogotá

    private final SpaceClient spaces = mock(SpaceClient.class);
    private final QuoteService service = new QuoteService(spaces, PriceCalculator.standard());

    private static SpaceInfo sala(long precioHora, String zona) {
        return new SpaceInfo(ID, "Sala Andes", 10, precioHora, ZoneId.of(zona), Map.of());
    }

    @Test
    void US_BKG_08_CA1_cotizaConLaTarifaYLaZonaDelEspacio() {
        when(spaces.getActiveSpace(ID, ANA)).thenReturn(sala(50_000, "America/Bogota"));

        Quote quote = service.quote(ANA, ID, LUNES_10, LUNES_10.plusSeconds(7_200));

        assertThat(quote.price().total()).isEqualTo(100_000);
        assertThat(quote.space().name()).isEqualTo("Sala Andes");
        assertThat(quote.startsAt()).isEqualTo(LUNES_10);
        assertThat(quote.endsAt()).isEqualTo(LUNES_10.plusSeconds(7_200));
    }

    @Test
    void laZonaHorariaDelEspacioDecideLaHoraPico() {
        // 23:00Z a 01:00Z: lunes 18:00-20:00 en Bogotá (pico), pero en UTC cruzaría la medianoche
        Instant desde = Instant.parse("2026-01-19T23:00:00Z");
        when(spaces.getActiveSpace(ID, ANA)).thenReturn(sala(50_000, "America/Bogota"));

        assertThat(service.quote(ANA, ID, desde, desde.plusSeconds(7_200)).price().total()).isEqualTo(125_000);
    }

    @Test
    void usaLaTarifaVigenteEnCadaCotizacion() {
        when(spaces.getActiveSpace(ID, ANA)).thenReturn(sala(50_000, "America/Bogota"), sala(60_000, "America/Bogota"));

        long antes = service.quote(ANA, ID, LUNES_10, LUNES_10.plusSeconds(3_600)).price().total();
        long despues = service.quote(ANA, ID, LUNES_10, LUNES_10.plusSeconds(3_600)).price().total();

        assertThat(antes).isEqualTo(50_000);
        assertThat(despues).isEqualTo(60_000);
    }

    @Test
    void laFranjaInvalidaSeRechazaAntesDeCalcularElPrecio() {
        when(spaces.getActiveSpace(ID, ANA)).thenReturn(sala(50_000, "America/Bogota"));

        assertThatThrownBy(() -> service.quote(ANA, ID, LUNES_10, LUNES_10.plusSeconds(600)))
                .isInstanceOfSatisfying(BusinessRuleException.class, e -> assertThat(e.getRule()).isEqualTo("RN-BKG-01"));
    }

    @Test
    void consultaElEspacioConLaIdentidadDelUsuario() {
        when(spaces.getActiveSpace(ID, ANA)).thenReturn(sala(50_000, "America/Bogota"));

        service.quote(ANA, ID, LUNES_10, LUNES_10.plusSeconds(3_600));

        verify(spaces).getActiveSpace(ID, ANA);
    }

    @Test
    void siElEspacioNoExisteSePropagaElError() {
        when(spaces.getActiveSpace(ID, ANA)).thenThrow(new SpaceNotFoundException("no existe"));

        assertThatThrownBy(() -> service.quote(ANA, ID, LUNES_10, LUNES_10.plusSeconds(3_600)))
                .isInstanceOf(SpaceNotFoundException.class);
    }

    @Test
    void siResourceServiceNoRespondeSePropagaElError() {
        when(spaces.getActiveSpace(ID, ANA)).thenThrow(new SpaceUnavailableException("caído"));

        assertThatThrownBy(() -> service.quote(ANA, ID, LUNES_10, LUNES_10.plusSeconds(3_600)))
                .isInstanceOf(SpaceUnavailableException.class);
    }
}
