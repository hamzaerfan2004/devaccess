package com.hamzaerfan.devaccess.ai;

import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import com.hamzaerfan.devaccess.dto.AIExplanationResponse;
import com.hamzaerfan.devaccess.dto.AnalysisNode;
import com.hamzaerfan.devaccess.dto.AnalysisViolation;

@Component
@ConditionalOnProperty(
    prefix = "devaccess.ai",
    name = "provider",
    havingValue = "mock",
    matchIfMissing = true
)
public class MockAIProvider implements AIProvider {

    @Override
    public AIExplanationResponse generateExplanation(
        AnalysisViolation violation,
        AnalysisNode node
    ) {
        String problem = violation.getHelp()
            + "\n\n"
            + "Affected HTML: " + node.getHtml()
            + "\n\n"
            + "Why it failed: " + node.getFailureSummary();

        String userImpact = switch (violation.getRuleId()) {
            case "landmark-one-main" ->
                "Screen reader users can navigate directly to the main "
                + "content landmark. Without it, they may have to navigate "
                + "through more page content to find the primary content.";

            case "page-has-heading-one" ->
                "A level-one heading helps users understand the page's "
                + "main topic. Screen reader users can also use headings "
                + "to navigate and understand the page structure.";

            case "region" ->
                "Screen reader users often navigate pages using landmarks "
                + "to move between major sections. Content outside "
                + "landmarks can be harder to locate and navigate.";

            default ->
                "This accessibility issue may make the page harder "
                + "to navigate or use for people with disabilities. "
                + "The exact impact depends on the affected page "
                + "and how users interact with it.";
        };

        String recommendedFix = switch (violation.getRuleId()) {
            case "landmark-one-main" ->
                "Add one <main> element around the page's primary content. "
                + "Keep site-wide elements such as the header, navigation "
                + "and footer outside it where appropriate.";

            case "page-has-heading-one" ->
                "Add a descriptive <h1> heading that identifies the page's "
                + "main topic. Use a logical heading hierarchy for the "
                + "content that follows.";

            case "region" ->
                "Place each piece of page content inside an appropriate "
                + "landmark. Use <main> for primary content, <nav> for "
                + "navigation, and other landmarks where they make sense. "
                + "Do not put all content inside <main> indiscriminately.";

            default ->
                "Inspect the affected element and its surrounding page "
                + "structure, then apply the appropriate semantic HTML "
                + "or accessibility fix.";
        };

        String codeExample = switch (violation.getRuleId()) {
            case "landmark-one-main" ->
                "<header>\n"
                + "  <!-- Site header -->\n"
                + "</header>\n\n"
                + "<main>\n"
                + "  <h1>Page title</h1>\n"
                + "  <!-- Primary page content -->\n"
                + "</main>\n\n"
                + "<footer>\n"
                + "  <!-- Site footer -->\n"
                + "</footer>";

            case "page-has-heading-one" ->
                "<main>\n"
                + "  <h1>About our services</h1>\n"
                + "  <h2>What we offer</h2>\n"
                + "  <p>Information about our services...</p>\n"
                + "</main>";

            case "region" ->
                "<main>\n"
                + "  <h1>Page title</h1>\n"
                + "  <p>Primary page content...</p>\n"
                + "  <a href=\"/details\">Read more</a>\n"
                + "</main>";

            default ->
                "A specific code example is not available for this rule.";
        };

        String verification = switch (violation.getRuleId()) {
            case "landmark-one-main" ->
                "Rescan the page and check that this violation is no longer "
                + "reported. Inspect the page's landmarks to confirm there "
                + "is exactly one main landmark containing the primary content.";

            case "page-has-heading-one" ->
                "Rescan the page and check that this violation is no longer "
                + "reported. Confirm that the page has a descriptive level-one "
                + "heading and that the remaining headings follow a logical hierarchy.";

            case "region" ->
                "Rescan the page and check that this violation is no longer "
                + "reported. Inspect the affected elements to confirm each "
                + "is inside an appropriate landmark. Also test landmark "
                + "navigation with a screen reader.";

            default ->
                "Rescan the page to check whether the violation has been "
                + "resolved. Manually test the affected functionality as well.";
        };

        return new AIExplanationResponse(
            problem,
            userImpact,
            recommendedFix,
            codeExample,
            verification
        );
    }
}