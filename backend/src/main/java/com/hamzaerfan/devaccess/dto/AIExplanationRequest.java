package com.hamzaerfan.devaccess.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;

public class AIExplanationRequest {

    @NotBlank(message = "Rule ID is required")
    private String ruleId;

    @Min(value = 0, message = "Node index cannot be negative")
    private int nodeIndex;

    public AIExplanationRequest() {
    }

    public String getRuleId() {
        return ruleId;
    }

    public void setRuleId(String ruleId) {
        this.ruleId = ruleId;
    }

    public int getNodeIndex() {
        return nodeIndex;
    }

    public void setNodeIndex(int nodeIndex) {
        this.nodeIndex = nodeIndex;
    }
}