package com.sitespend.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Pulls the JSON object out of a model reply that may wrap it in prose or code fences. */
final class AiJson {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private AiJson() {
    }

    static JsonNode object(String text) {
        if (text == null) {
            return MAPPER.createObjectNode();
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return MAPPER.createObjectNode();
        }
        try {
            return MAPPER.readTree(text.substring(start, end + 1));
        } catch (Exception e) {
            return MAPPER.createObjectNode();
        }
    }

    static String text(JsonNode node, String field, int maxLength) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String s = value.asText().trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return null;
        }
        return s.length() > maxLength ? s.substring(0, maxLength) : s;
    }
}
