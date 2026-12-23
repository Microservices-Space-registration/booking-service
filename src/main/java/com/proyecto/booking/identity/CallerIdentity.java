package com.proyecto.booking.identity;

import java.util.UUID;

/**
 * Quién llama, según las cabeceras que pone el gateway (RN-AUTH-10). {@code email} puede ser null: solo
 * hace falta al crear una reserva, que lo copia para los eventos.
 */
public record CallerIdentity(UUID userId, Role role, String email) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
