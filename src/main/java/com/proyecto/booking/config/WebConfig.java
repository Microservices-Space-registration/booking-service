package com.proyecto.booking.config;

import com.proyecto.booking.identity.CallerIdentityResolver;
import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final CallerIdentityResolver identityResolver;

    public WebConfig(CallerIdentityResolver identityResolver) {
        this.identityResolver = identityResolver;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(identityResolver);
    }
}
