package com.proyecto.booking.identity;

import java.util.Locale;
import java.util.UUID;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Entrega la identidad a los controladores leyendo X-User-Id, X-User-Role y X-User-Email. Este servicio no valida
 * el JWT (lo hace el gateway, que borra esas cabeceras si las envía el cliente); si faltan o son inválidas, 401.
 */
@Component
public class CallerIdentityResolver implements HandlerMethodArgumentResolver {

    public static final String USER_ID = "X-User-Id";
    public static final String USER_ROLE = "X-User-Role";
    public static final String USER_EMAIL = "X-User-Email";
    private static final int MAX_EMAIL = 254;

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return CallerIdentity.class.equals(parameter.getParameterType());
    }

    @Override
    public CallerIdentity resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
            NativeWebRequest request, WebDataBinderFactory binderFactory) {
        return new CallerIdentity(userId(request.getHeader(USER_ID)), role(request.getHeader(USER_ROLE)),
                email(request.getHeader(USER_EMAIL)));
    }

    private static UUID userId(String header) {
        if (header == null || header.isBlank()) {
            throw new UnauthenticatedException("Falta la identidad del usuario");
        }
        String value = header.trim();
        try {
            UUID id = UUID.fromString(value);
            // UUID.fromString acepta formas incompletas como "1-1-1-1-1": solo se admite la forma canónica
            if (!id.toString().equals(value.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException();
            }
            return id;
        } catch (IllegalArgumentException e) {
            throw new UnauthenticatedException("La identidad del usuario no es válida");
        }
    }

    private static Role role(String header) {
        if (header == null || header.isBlank()) {
            throw new UnauthenticatedException("Falta el rol del usuario");
        }
        try {
            return Role.valueOf(header.trim());
        } catch (IllegalArgumentException e) {
            throw new UnauthenticatedException("El rol del usuario no es válido");
        }
    }

    /** El email es opcional aquí; quien lo necesita (crear una reserva) lo exige. */
    private static String email(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        String value = header.trim();
        if (value.length() > MAX_EMAIL) {
            throw new UnauthenticatedException("El email del usuario no es válido");
        }
        return value;
    }
}
