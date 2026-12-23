package com.proyecto.booking.config;

import com.proyecto.booking.pricing.PriceCalculator;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    /** Única fuente de la hora: las pruebas la sustituyen por un reloj fijo. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    PriceCalculator priceCalculator() {
        return PriceCalculator.standard();
    }
}
