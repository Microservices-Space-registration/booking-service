package com.proyecto.booking.config;

import com.proyecto.booking.space.HttpSpaceClient;
import com.proyecto.booking.space.ResourceServiceProperties;
import com.proyecto.booking.space.SpaceClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class SpaceClientConfig {

    @Bean
    public SpaceClient spaceClient(ResourceServiceProperties props) {
        // HttpURLConnection aplica el tiempo de lectura a cada lectura del socket, también al cuerpo.
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(props.connectTimeout());
        factory.setReadTimeout(props.readTimeout());
        return new HttpSpaceClient(RestClient.builder().baseUrl(props.url()).requestFactory(factory).build());
    }
}
