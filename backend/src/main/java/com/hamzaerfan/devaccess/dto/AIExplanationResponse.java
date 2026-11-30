package com.hamzaerfan.devaccess.dto;

public class AIExplanationResponse {

    private String problem;
    private String userImpact;
    private String recommendedFix;
    private String codeExample;
    private String verification;

    public AIExplanationResponse(
        String problem,
        String userImpact,
        String recommendedFix,
        String codeExample,
        String verification
    ) {
        this.problem = problem;
        this.userImpact = userImpact;
        this.recommendedFix = recommendedFix;
        this.codeExample = codeExample;
        this.verification = verification;
    }

    public String getProblem() {
        return problem;
    }

    public String getUserImpact() {
        return userImpact;
    }

    public String getRecommendedFix() {
        return recommendedFix;
    }

    public String getCodeExample() {
        return codeExample;
    }

    public String getVerification() {
        return verification;
    }
}