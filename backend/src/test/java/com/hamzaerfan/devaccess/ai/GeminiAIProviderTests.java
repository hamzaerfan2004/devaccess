package com.hamzaerfan.devaccess.ai;

import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClientResponseException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import tools.jackson.databind.ObjectMapper;


import java.util.List;

import org.junit.jupiter.api.Test;

import com.hamzaerfan.devaccess.dto.AIExplanationResponse;
import com.hamzaerfan.devaccess.dto.GeminiResponse;

class GeminiAIProviderTests {

    @Test
    void shouldExtractTextFromModelOutputAndIgnoreThoughtSteps() {

        GeminiResponse.Content thoughtContent = new GeminiResponse.Content();
        thoughtContent.setType("text");
        thoughtContent.setText("Internal thought");

        GeminiResponse.Step thoughtStep = new GeminiResponse.Step();
        thoughtStep.setType("thought");
        thoughtStep.setContent(List.of(thoughtContent));

        GeminiResponse.Content outputContent = new GeminiResponse.Content();
        outputContent.setType("text");
        outputContent.setText("{\"problem\":\"Missing main landmark\"}");

        GeminiResponse.Step outputStep = new GeminiResponse.Step();
        outputStep.setType("model_output");
        outputStep.setContent(List.of(outputContent));

        GeminiResponse response = new GeminiResponse();
        response.setSteps(List.of(thoughtStep, outputStep));

        GeminiAIProvider provider = new GeminiAIProvider(
                null, null, null, null, null
        );

        String result = provider.extractModelOutputText(response);

        assertEquals(
                "{\"problem\":\"Missing main landmark\"}",
                result
        );
    }

    @Test
    void shouldRejectEmptyGeminiResponse() {

        GeminiAIProvider provider = new GeminiAIProvider(
                null, null, null, null, null
        );

        assertThrows(
                IllegalStateException.class,
                () -> provider.extractModelOutputText(null)
        );
    }

    @Test
    void shouldAcceptCompletedGeminiResponse() {

        GeminiResponse response = new GeminiResponse();
        response.setStatus("completed");

        GeminiAIProvider provider = new GeminiAIProvider(
            null, null, null, null, null
        );

        provider.validateResponseStatus(response);
    }

    @Test
    void shouldRejectIncompleteOrNullGeminiResponse() {

        GeminiResponse response = new GeminiResponse();
        response.setStatus("in_progress");

        GeminiAIProvider provider = new GeminiAIProvider(
            null, null, null, null, null
        );

        assertThrows(
            IllegalStateException.class,
            () -> provider.validateResponseStatus(response)
        );

        assertThrows(
            IllegalStateException.class,
            () -> provider.validateResponseStatus(null)
        );
    }

    @Test
    void shouldParseValidExplanationJson() {
        GeminiAIProvider provider = new GeminiAIProvider(
            null, null, null, null, new ObjectMapper()
        );

        String json = """
            {
                "problem": "The page is missing a main landmark.",
                "userImpact": "Screen reader users may struggle to find the main content.",
                "recommendedFix": "Add a main element around the primary content.",
                "codeExample": "<main>...</main>",
                "verification": "Rescan the page and check the main landmark."
            }
            """;

        AIExplanationResponse result = provider.parseExplanation(json);

        assertEquals("The page is missing a main landmark.", result.getProblem());
        assertEquals("Screen reader users may struggle to find the main content.", result.getUserImpact());
        assertEquals("Add a main element around the primary content.", result.getRecommendedFix());
        assertEquals("<main>...</main>", result.getCodeExample());
        assertEquals("Rescan the page and check the main landmark.", result.getVerification());
    }

    @Test
    void shouldRejectExplanationWithEmptyCodeExample() {
        GeminiAIProvider provider = new GeminiAIProvider(
            null, null, null, null, new ObjectMapper()
        );

        String json = """
            {
                "problem": "The page is missing a main landmark.",
                "userImpact": "Screen reader users may struggle to find the main content.",
                "recommendedFix": "Add a main element around the primary content.",
                "codeExample": "",
                "verification": "Rescan the page."
            }
            """;

        assertThrows(
            IllegalStateException.class,
            () -> provider.parseExplanation(json)
        );
    }

    @Test
    void shouldRejectExplanationWithEmptyMarkdownCodeBlock() {
        GeminiAIProvider provider = new GeminiAIProvider(
            null, null, null, null, new ObjectMapper()
        );

        String json = """
            {
                "problem": "A problem",
                "userImpact": "An impact",
                "recommendedFix": "A fix",
                "codeExample": "```html\\n```",
                "verification": "A verification"
            }
            """;

        assertThrows(
            IllegalStateException.class,
            () -> provider.parseExplanation(json)
        );
    }

    @Test
    void shouldRejectInvalidExplanationJson() {
        GeminiAIProvider provider = new GeminiAIProvider(
            null, null, null, null, new ObjectMapper()
        );

        assertThrows(
            IllegalStateException.class,
            () -> provider.parseExplanation("{ invalid json }")
        );
    }

    @Test
    void shouldConvertGeminiRateLimitErrorIntoControlledException() {
        GeminiAIProvider provider = new GeminiAIProvider(
            null, null, null, null, null
        );

        RestClientResponseException geminiException =
            new RestClientResponseException(
                "Too many requests",
                HttpStatus.TOO_MANY_REQUESTS,
                "Too Many Requests",
                null,
                null,
                null
            );

        IllegalStateException result =
            provider.handleApiError(geminiException);

        assertEquals(
            "Gemini API request failed with HTTP status 429.",
            result.getMessage()
        );
        assertEquals(geminiException, result.getCause());
    }
}