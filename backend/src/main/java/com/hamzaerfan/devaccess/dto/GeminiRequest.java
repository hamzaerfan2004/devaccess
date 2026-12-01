package com.hamzaerfan.devaccess.dto;


import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

public class GeminiRequest {

    private String model;
    private String input;
    private boolean store;
    @JsonProperty("response_format")
    private ResponseFormat responseFormat;

    public static class ResponseFormat {

        private String type;
        @JsonProperty("mime_type")
        private String mimeType;
        private Map<String, Object> schema;

        public String getType() {
            return type;
        }

        public void setType(String type) {
            this.type = type;
        }

        public String getMimeType() {
            return mimeType;
        }

        public void setMimeType(String mimeType) {
            this.mimeType = mimeType;
        }

        public Map<String, Object> getSchema() {
            return schema;
        }

        public void setSchema(Map<String, Object> schema) {
            this.schema = schema;
        }
    }
    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getInput() {
        return input;
    }

    public void setInput(String input) {
        this.input = input;
    }

    public boolean isStore() {
        return store;
    }

    public void setStore(boolean store) {
        this.store = store;
    }

    public ResponseFormat getResponseFormat() {
        return responseFormat;
    }

    public void setResponseFormat(ResponseFormat responseFormat) {
        this.responseFormat = responseFormat;
    }
}