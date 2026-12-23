package com.proyecto.booking.web;

/** Formato admitido para el id de un espacio (UUID, pero sin atar el servicio a ello): evita caracteres de ruta o de URL. */
final class SpaceIds {

    static final String PATTERN = "[A-Za-z0-9_-]{1,64}";
    static final String MESSAGE = "El identificador del espacio no es válido";

    private SpaceIds() {
    }
}
