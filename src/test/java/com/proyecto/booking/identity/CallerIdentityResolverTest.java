package com.proyecto.booking.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.MethodParameter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

class CallerIdentityResolverTest {

    private static final String ID = "0b9d5c7e-3a4f-4f6e-9a55-2f1c8d7e6a10";
    private final CallerIdentityResolver resolver = new CallerIdentityResolver();

    private CallerIdentity resolve(String id, String role, String email) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (id != null) request.addHeader("X-User-Id", id);
        if (role != null) request.addHeader("X-User-Role", role);
        if (email != null) request.addHeader("X-User-Email", email);
        return resolver.resolveArgument(null, null, new ServletWebRequest(request), null);
    }

    @Nested
    class Valida {

        @Test
        void leeLasTresCabeceras() {
            CallerIdentity caller = resolve(ID, "USER", "ana@mail.com");

            assertThat(caller.userId()).isEqualTo(UUID.fromString(ID));
            assertThat(caller.role()).isEqualTo(Role.USER);
            assertThat(caller.email()).isEqualTo("ana@mail.com");
            assertThat(caller.isAdmin()).isFalse();
        }

        @Test
        void elAdminSeReconoce() {
            assertThat(resolve(ID, "ADMIN", null).isAdmin()).isTrue();
        }

        @Test
        void elEmailEsOpcionalYSeRecorta() {
            assertThat(resolve(ID, "USER", null).email()).isNull();
            assertThat(resolve(ID, "USER", "   ").email()).isNull();
            assertThat(resolve(ID, "USER", "  ana@mail.com ").email()).isEqualTo("ana@mail.com");
        }

        @Test
        void unUuidEnMayusculasSeAcepta() {
            assertThat(resolve(ID.toUpperCase(), "USER", null).userId()).isEqualTo(UUID.fromString(ID));
        }

        @Test
        void unEmailDe254CaracteresSeAcepta() {
            assertThat(resolve(ID, "USER", "a".repeat(254)).email()).hasSize(254);
        }

        @Test
        void soloSoportaElTipoCallerIdentity() throws Exception {
            Method method = CallerIdentityResolverTest.class.getDeclaredMethod("metodo", CallerIdentity.class, String.class);

            assertThat(resolver.supportsParameter(new MethodParameter(method, 0))).isTrue();
            assertThat(resolver.supportsParameter(new MethodParameter(method, 1))).isFalse();
        }
    }

    @Nested
    class SinIdentidad {

        @ParameterizedTest(name = "X-User-Id [{0}]")
        @NullAndEmptySource
        @ValueSource(strings = {"   ", "no-es-uuid", "1-1-1-1-1", "0b9d5c7e3a4f4f6e9a552f1c8d7e6a10", ID + "0"})
        void idAusenteOInvalido_401(String id) {
            assertThatThrownBy(() -> resolve(id, "USER", null)).isInstanceOf(UnauthenticatedException.class);
        }

        @ParameterizedTest(name = "X-User-Role [{0}]")
        @NullAndEmptySource
        @ValueSource(strings = {"   ", "SUPERUSER", "user", "Admin", "USER,ADMIN"})
        void rolAusenteOInvalido_401(String role) {
            assertThatThrownBy(() -> resolve(ID, role, null)).isInstanceOf(UnauthenticatedException.class);
        }

        @Test
        void unEmailDemasiadoLargoEsInvalido_401() {
            assertThatThrownBy(() -> resolve(ID, "USER", "a".repeat(255))).isInstanceOf(UnauthenticatedException.class);
        }
    }

    @SuppressWarnings("unused")
    void metodo(CallerIdentity caller, String otro) {
    }
}
