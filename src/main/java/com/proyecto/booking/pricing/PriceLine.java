package com.proyecto.booking.pricing;

/** Una línea del desglose, en pesos enteros (COP). Los descuentos son negativos. */
public record PriceLine(String code, String description, long amount) {
}
