package com.proyecto.booking.domain;

/** Una regla de negocio (RN-*) impide la operación: 422. {@code rule} es el id de la regla, para que el cliente lo muestre. */
public class BusinessRuleException extends RuntimeException {

    private final String rule;

    public BusinessRuleException(String rule, String message) {
        super(message);
        this.rule = rule;
    }

    public String getRule() {
        return rule;
    }
}
