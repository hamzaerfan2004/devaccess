package com.hamzaerfan.devaccess.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class GeminiSchemaTests {
    @Test
    void shouldCreateSchemaWithFiveRequiredStringFields() {

        Map<String, Object> schema = GeminiSchema.create();

        assertEquals("object", schema.get("type"));
        assertEquals(false, schema.get("additionalProperties"));

        @SuppressWarnings("unchecked")
        Map<String, Object> properties =
            (Map<String, Object>) schema.get("properties");

        assertEquals(5, properties.size());

        @SuppressWarnings("unchecked")
        Map<String, Object> codeExampleSchema = (Map<String, Object>) properties.get("codeExample");

        assertTrue(
            codeExampleSchema.get("description").toString().contains(("non-empty corrected HTML or code example"))
        );

        List<String> expectedFields = List.of(
            "problem",
            "userImpact",
            "recommendedFix",
            "codeExample",
            "verification"
        );

        assertTrue(properties.keySet().containsAll(expectedFields));

        for (String field : expectedFields) {
            @SuppressWarnings("unchecked")
            Map<String, Object> fieldSchema =
                (Map<String, Object>) properties.get(field);

            assertEquals("string", fieldSchema.get("type"));
        }

        @SuppressWarnings("unchecked")
        List<String> required =
            (List<String>) schema.get("required");

        assertEquals(expectedFields.size(), required.size());
        assertTrue(required.containsAll(expectedFields));
    }
}