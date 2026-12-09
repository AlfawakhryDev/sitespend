package com.sitespend.ai;

import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;

@Configuration
@EnableAsync
public class AiConfig {

    @Bean
    public AiClient aiClient(@Value("${app.ai.enabled}") boolean enabled, @Value("${app.ai.model-ids}") List<String> modelIds) {
        if (!enabled) {
            return request -> {
                throw new AiUnavailableException("AI features are not switched on in this environment.");
            };
        }
        BedrockRuntimeClient client = BedrockRuntimeClient.builder()
                .overrideConfiguration(ClientOverrideConfiguration.builder()
                        .apiCallTimeout(Duration.ofSeconds(60))
                        .build())
                .build();
        return new BedrockAiClient(client, modelIds.stream().map(String::trim).filter(m -> !m.isEmpty()).toList());
    }
}
