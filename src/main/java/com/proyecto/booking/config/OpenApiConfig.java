package com.proyecto.booking.config;

import com.proyecto.booking.identity.CallerIdentity;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    static {
        // La identidad llega por cabeceras del gateway: no es un parámetro que el cliente deba rellenar.
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(CallerIdentity.class);
    }

    @Bean
    OpenAPI bookingOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("booking-service")
                        .version("1.0.0")
                        .description("Reservas, precios, pagos simulados y eventos. Se usa a través del gateway con "
                                + "`Authorization: Bearer <accessToken>`; el gateway valida el token y envía "
                                + "X-User-Id, X-User-Role y X-User-Email. Errores como application/problem+json."))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
