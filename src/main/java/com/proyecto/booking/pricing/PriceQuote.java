package com.proyecto.booking.pricing;

import java.util.List;

/** Total en COP y su desglose; la suma de las líneas es siempre el total. */
public record PriceQuote(long total, List<PriceLine> breakdown) {
}
