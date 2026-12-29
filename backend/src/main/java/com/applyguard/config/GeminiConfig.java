package com.applyguard.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class GeminiConfig {

    @Value("${applyguard.gemini.api-key:}")
    private String apiKey;

    @Value("${applyguard.gemini.model:gemini-2.5-flash}")
    private String model;

    @Value("${applyguard.gemini.base-url}")
    private String baseUrl;

    @Value("${applyguard.gemini.timeout-seconds:45}")
    private int timeoutSeconds;

    @Bean
    public RestClient geminiRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(10).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(timeoutSeconds).toMillis());

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .build();
    }

    public String getApiKey() { return apiKey; }
    public String getModel() { return model; }
    public boolean isConfigured() { return apiKey != null && !apiKey.isBlank(); }
}
