package com.proyecto.booking.service;

import com.proyecto.booking.domain.SlotRules;
import com.proyecto.booking.identity.CallerIdentity;
import com.proyecto.booking.pricing.PriceCalculator;
import com.proyecto.booking.pricing.PriceQuote;
import com.proyecto.booking.space.SpaceClient;
import com.proyecto.booking.space.SpaceInfo;
import java.time.Instant;
import org.springframework.stereotype.Service;

/** US-BKG-08: precio de una franja sin reservar. Usa la tarifa y la zona horaria vigentes del espacio. */
@Service
public class QuoteService {

    private final SpaceClient spaces;
    private final PriceCalculator calculator;

    public QuoteService(SpaceClient spaces, PriceCalculator calculator) {
        this.spaces = spaces;
        this.calculator = calculator;
    }

    public Quote quote(CallerIdentity caller, String spaceId, Instant startsAt, Instant endsAt) {
        SpaceInfo space = spaces.getActiveSpace(spaceId, caller);
        SlotRules.validateShape(startsAt, endsAt, space.timezone());
        PriceQuote price = calculator.quote(space.pricePerHour(), space.timezone(), startsAt, endsAt);
        return new Quote(space, startsAt, endsAt, price);
    }

    public record Quote(SpaceInfo space, Instant startsAt, Instant endsAt, PriceQuote price) {
    }
}
