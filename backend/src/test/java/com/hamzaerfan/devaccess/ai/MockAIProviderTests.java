package com.hamzaerfan.devaccess.ai;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import com.hamzaerfan.devaccess.dto.AIExplanationResponse;
import com.hamzaerfan.devaccess.dto.AnalysisNode;
import com.hamzaerfan.devaccess.dto.AnalysisViolation;

public class MockAIProviderTests {
    
    private final MockAIProvider provider = new MockAIProvider();

    private AIExplanationResponse generateExplanation(String ruleId) {
        AnalysisViolation violation = new AnalysisViolation();
        violation.setRuleId(ruleId);
        violation.setHelp("Example accessibility issue");
        violation.setDescription("Example description");

        AnalysisNode node = new AnalysisNode();
        node.setHtml("<p>Example content</p>");
        node.setFailureSummary("Example failure");

        return provider.generateExplanation(violation, node);
    }

    @Test
    void shouldGenerateMainLandmarkExplanation() {
        AIExplanationResponse response =
            generateExplanation("landmark-one-main");

        assertTrue(response.getUserImpact().contains("main content landmark"));

        assertTrue(response.getRecommendedFix().contains("<main>"));

        assertTrue(response.getCodeExample().contains("<main>"));

        assertTrue(response.getVerification().contains("main landmark"));
    }

    @Test
    void shouldGenerateHeadingExplanation() {
        AIExplanationResponse response =
            generateExplanation("page-has-heading-one");

        assertTrue(response.getUserImpact().contains("level-one heading"));

        assertTrue(response.getRecommendedFix().contains("<h1>"));

        assertTrue(response.getCodeExample().contains("<h1>"));

        assertTrue(response.getVerification().contains("level-one heading"));
    }

    @Test
    void shouldGenerateRegionExplanation() {
        AIExplanationResponse response =
            generateExplanation("region");

        assertTrue(response.getUserImpact().contains("landmarks"));

        assertTrue(response.getRecommendedFix().contains("appropriate landmark"));

        assertTrue(response.getCodeExample().contains("<main>"));

        assertTrue(response.getVerification().contains("affected elements"));
    }

    @Test
    void shouldGenerateFallbackExplanationForUnknownRule() {
        AIExplanationResponse response =
            generateExplanation("unknown-rule");

        assertTrue(response.getUserImpact().contains("people with disabilities"));

        assertTrue(response.getRecommendedFix().contains("appropriate semantic HTML"));

        assertTrue(response.getCodeExample().contains("not available"));

        assertTrue(response.getVerification().contains("Rescan the page"));
    }
}
