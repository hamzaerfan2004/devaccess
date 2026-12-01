package com.hamzaerfan.devaccess.ai;

import com.hamzaerfan.devaccess.dto.GeminiRequest;
import org.springframework.stereotype.Component;

@Component
public class GeminiRequestFactory {

    public GeminiRequest create(String prompt) {
        GeminiRequest request = new GeminiRequest();
        request.setModel("gemini-3.5-flash-lite");
        request.setInput(prompt);
        request.setStore(false);
        GeminiRequest.ResponseFormat responseFormat = new GeminiRequest.ResponseFormat();
        responseFormat.setType("text");
        responseFormat.setMimeType("application/json");
        responseFormat.setSchema(GeminiSchema.create());
        request.setResponseFormat(responseFormat);
        return request;
    }
}
