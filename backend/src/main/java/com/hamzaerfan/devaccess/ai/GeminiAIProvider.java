package com.hamzaerfan.devaccess.ai;

import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import com.hamzaerfan.devaccess.dto.AIExplanationResponse;
import com.hamzaerfan.devaccess.dto.AnalysisNode;
import com.hamzaerfan.devaccess.dto.AnalysisViolation;
import com.hamzaerfan.devaccess.exception.AIProviderException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.client.RestClient;
import com.hamzaerfan.devaccess.dto.GeminiRequest;
import com.hamzaerfan.devaccess.dto.GeminiResponse;
import tools.jackson.core.JacksonException;

@Component
@ConditionalOnProperty(prefix = "devaccess.ai", name = "provider", havingValue = "gemini")
public class GeminiAIProvider implements AIProvider {
    private final RestClient restClient;
    private final String apiKey;
    private final GeminiRequestFactory requestFactory;
    private final GeminiPromptBuilder promptBuilder;
    private final tools.jackson.databind.ObjectMapper objectMapper;

    public GeminiAIProvider(
        @Qualifier("geminiRestClient") RestClient restClient,
        @Value("${devaccess.ai.gemini.api-key}") String apiKey,
        GeminiRequestFactory requestFactory,
        GeminiPromptBuilder promptBuilder,
        tools.jackson.databind.ObjectMapper objectMapper
    ) {
        this.restClient = restClient;
        this.apiKey = apiKey;
        this.requestFactory = requestFactory;
        this.promptBuilder = promptBuilder;
        this.objectMapper = objectMapper;
    }

    @Override
    public AIExplanationResponse generateExplanation(
        AnalysisViolation violation,
        AnalysisNode node
    ) {
        GeminiRequest request = requestFactory.create(
            promptBuilder.build(violation, node)
        );
        GeminiResponse response;
        try {
            response = restClient.post()
                    .uri("/v1beta/interactions")
                    .header("x-goog-api-key", apiKey)
                    .body(request)
                    .retrieve()
                    .body(GeminiResponse.class);
        } catch (RestClientResponseException exception) {
            throw handleApiError(exception);
        } catch (ResourceAccessException exception) {
            throw new AIProviderException(
                    "The AI explanation service is temporarily unavailable. Please try again later.",
                    exception);
        }
        validateResponseStatus(response);
        return parseExplanation(extractModelOutputText(response));
    }

    AIProviderException handleApiError(RestClientResponseException exception) {
        return new AIProviderException(
                "The AI explanation service is temporarily unavailable. Please try again later.",
                exception);
    }

    AIExplanationResponse parseExplanation(String generatedText) {
        AIExplanationResponse explanation;
        try {
            explanation = objectMapper.readValue(generatedText, AIExplanationResponse.class);
        } catch (JacksonException exception) {
            throw new AIProviderException(
                    "The AI explanation service returned an invalid response. Please try again.",
                    exception);
        }
        if (explanation == null || !hasUsableCodeExample(explanation.getCodeExample())) {
            throw new AIProviderException(
                    "The AI explanation service returned an incomplete response. Please try again.",
                    null);
        }
        return explanation;
    }

    private boolean hasUsableCodeExample(String codeExample) {
        if (codeExample == null || codeExample.isBlank()) {
            return false;
        }
        String content = codeExample
            .replaceAll("(?s)```[a-zA-Z0-9_-]*\\s*", "")
            .replace("```", "")
            .trim();
        return !content.isBlank();
    }

    void validateResponseStatus(GeminiResponse response) {
        if (response == null || !"completed".equals(response.getStatus())) {
            throw new AIProviderException(
                    "The AI explanation service did not complete the request. Please try again.",
                    null);
        }
    }

    String extractModelOutputText(GeminiResponse response) {
        if (response == null || response.getSteps() == null) {
            throw new AIProviderException(
                    "The AI explanation service returned an empty response.", null);
        }
        for (GeminiResponse.Step step : response.getSteps()) {
            if (!"model_output".equals(step.getType()) || step.getContent() == null) {
                continue;
            }
            for (GeminiResponse.Content content : step.getContent()) {
                if ("text".equals(content.getType()) && content.getText() != null) {
                    return content.getText();
                }
            }
        }
        throw new AIProviderException(
                "The AI explanation service returned no explanation text.", null);
    }
}
