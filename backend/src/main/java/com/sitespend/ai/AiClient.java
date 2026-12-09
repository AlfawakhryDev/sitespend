package com.sitespend.ai;

/** Thin port over the model provider, so the app and its tests never depend on Bedrock directly. */
@FunctionalInterface
public interface AiClient {

    AiResponse complete(AiRequest request);
}
