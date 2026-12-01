package com.hamzaerfan.devaccess.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient analysisRestClient(
        RestClient.Builder builder,
        @Value("${analysis.service.base-url}") String baseUrl) {

        return builder
                .baseUrl(baseUrl)
                .build();
    }
    @Bean
    public RestClient geminiRestClient(
        RestClient.Builder builder,
        @Value("${devaccess.ai.gemini.base-url}") String baseUrl) {

        return builder.baseUrl(baseUrl).build();
    }
}
