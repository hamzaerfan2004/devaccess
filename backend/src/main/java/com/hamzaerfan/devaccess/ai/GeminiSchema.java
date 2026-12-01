package com.hamzaerfan.devaccess.ai;

import java.util.List;
import java.util.Map;

public class GeminiSchema {

    public static Map<String, Object> create() {

        Map<String, Object> properties = Map.of(
            "problem", Map.of("type", "string"),
            "userImpact", Map.of("type", "string"),
            "recommendedFix", Map.of("type", "string"),
            "codeExample", Map.of(
                "type", "string",
            "description", "A non-empty corrected HTML or code example. Include the actual corrected code in a Markdown code block. Do not leave this field empty."
            ),
            "verification", Map.of("type", "string")
        );

        return Map.of(
        "type", "object",
        "additionalProperties", false,
        "properties", properties,
        "required", List.of(
                "problem",
                "userImpact",
                "recommendedFix",
                "codeExample",
                "verification"
            )
        );
    }
}