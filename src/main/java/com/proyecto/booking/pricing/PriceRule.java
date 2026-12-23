package com.proyecto.booking.pricing;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Una regla de precio intercambiable (patrón Strategy, RN-PRC). Recibe la reserva y el subtotal exacto acumulado
 * por las reglas anteriores, y devuelve su ajuste o vacío si no aplica. Sin Spring ni redondeos.
 */
public interface PriceRule {
    Optional<PriceAdjustment> apply(PricingContext context, BigDecimal subtotal);
}
