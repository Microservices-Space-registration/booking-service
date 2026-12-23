package com.proyecto.booking.space;

/** No se pudo consultar resource-service (caído, lento, respuesta inválida o circuito abierto): 503, no se asume nada (RN-BKG-07). */
public class SpaceUnavailableException extends RuntimeException {
    public SpaceUnavailableException(String message) {
        super(message);
    }

    public SpaceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
