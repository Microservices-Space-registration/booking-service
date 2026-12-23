package com.proyecto.booking.space;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("resource-service")
public record ResourceServiceProperties(String url, Duration connectTimeout, Duration readTimeout) {
}
