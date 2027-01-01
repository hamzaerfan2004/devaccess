package com.hamzaerfan.devaccess.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.ObjectMapper;

class GeminiResponseTests {

    @Test
    void shouldDeserializeGeminiResponse() throws Exception {
        String json = """
            {
                "status": "completed",
                "steps": [
                    {
                        "type": "thought",
                        "content": [
                            {
                                "type": "text",
                                "text": "Internal thought"
                            }
                        ]
                    },
                    {
                        "type": "model_output",
                        "content": [
                            {
                                "type": "text",
                                "text": "{\\"problem\\":\\"Missing main landmark\\"}"
                            }
                        ]
                    }
                ]
            }
            """;

        ObjectMapper objectMapper = new ObjectMapper();

        GeminiResponse response =
            objectMapper.readValue(json, GeminiResponse.class);

        assertEquals("completed", response.getStatus());
        assertEquals(2, response.getSteps().size());

        assertEquals("thought", response.getSteps().get(0).getType());
        assertEquals("model_output", response.getSteps().get(1).getType());

        assertEquals(
            "{\"problem\":\"Missing main landmark\"}",
            response.getSteps().get(1).getContent().get(0).getText()
        );
    }
}