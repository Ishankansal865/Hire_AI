package com.hireai.llm;

/** Pulls the first JSON object out of a model reply (handles ```json fences and chatter). */
public final class JsonExtractor {

    private JsonExtractor() {}

    public static String extractObject(String text) {
        if (text == null) throw new LlmException("No text to parse");
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) throw new LlmException("No JSON object found in model output");
        return text.substring(start, end + 1);
    }
}
