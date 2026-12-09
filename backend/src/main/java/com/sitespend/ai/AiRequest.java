package com.sitespend.ai;

/** One model call: instructions, the user turn, and optionally one image or PDF. */
public record AiRequest(String system, String prompt, byte[] attachment, String mediaType, int maxTokens) {

    public static AiRequest text(String system, String prompt, int maxTokens) {
        return new AiRequest(system, prompt, null, null, maxTokens);
    }
}
