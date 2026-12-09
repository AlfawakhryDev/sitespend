package com.sitespend;

import com.sitespend.ai.AiClient;
import com.sitespend.ai.AiResponse;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Deterministic stand-in for Bedrock so tests never call AWS. */
@TestConfiguration
public class StubAi {

    @Bean
    @Primary
    public AiClient stubAiClient() {
        return request -> {
            String system = request.system();
            if (system.contains("read receipts")) {
                return new AiResponse("Here you go: {\"vendor\":\"Ezz Steel\",\"amount\":\"12,400.50\","
                        + "\"date\":\"2099-01-01\",\"category\":\"materials\",\"description\":\"Rebar\"}", 1500, 80);
            }
            if (system.contains("review submitted expenses")) {
                return new AiResponse("{\"level\":\"none\",\"reason\":\"\"}", 600, 20);
            }
            return new AiResponse("Stub answer from your data.", 2000, 100);
        };
    }
}
