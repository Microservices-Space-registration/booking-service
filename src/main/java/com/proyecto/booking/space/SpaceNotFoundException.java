package com.proyecto.booking.space;

/** El espacio no existe o no está ACTIVE: 404 (RN-RES-06). */
public class SpaceNotFoundException extends RuntimeException {
    public SpaceNotFoundException(String message) {
        super(message);
    }
}
