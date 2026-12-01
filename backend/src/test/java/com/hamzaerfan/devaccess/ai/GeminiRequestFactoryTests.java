package com.hamzaerfan.devaccess.ai;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

import com.hamzaerfan.devaccess.dto.GeminiRequest;

public class GeminiRequestFactoryTests {
    @Test
    void shouldCreateGeminiRequestWithPromptAndModel() {
        GeminiRequestFactory factory = new GeminiRequestFactory();
        GeminiRequest request = factory.create("Explain this accessibility issue.");
        assertEquals("gemini-3.5-flash-lite", request.getModel());
        assertEquals("Explain this accessibility issue.", request.getInput());
        assertFalse(request.isStore());
        assertNotNull(request.getResponseFormat());
        GeminiRequest.ResponseFormat responseFormat = request.getResponseFormat();
        assertEquals("text", responseFormat.getType());
        assertEquals("application/json", responseFormat.getMimeType());
        assertNotNull(responseFormat.getSchema());
        assertEquals("object", responseFormat.getSchema().get("type"));
        assertEquals(false, responseFormat.getSchema().get("additionalProperties"));
        assertEquals(
            List.of("problem", "userImpact", "recommendedFix", "codeExample", "verification"),
            responseFormat.getSchema().get("required")
        );
    }
}
