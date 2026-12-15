package com.huydaoz.aitripplanner.trip;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.llm.gemini")
public record GeminiProperties(String apiKey, String model, String baseUrl) {
    @Override
    public String toString() {
        return "GeminiProperties[apiKeyConfigured=" + (apiKey != null && !apiKey.isBlank())
                + ", model=" + model + ", baseUrl=" + baseUrl + "]";
    }
}
