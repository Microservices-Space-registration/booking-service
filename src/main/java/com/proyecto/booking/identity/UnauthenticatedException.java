package com.proyecto.booking.identity;

/** Falta la identidad que debía poner el gateway, o es inválida: 401. */
public class UnauthenticatedException extends RuntimeException {
    public UnauthenticatedException(String message) {
        super(message);
    }
}
