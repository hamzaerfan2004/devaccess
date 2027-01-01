package com.hamzaerfan.devaccess.service;

import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;

import com.hamzaerfan.devaccess.dto.AIExplanationResponse;
import com.hamzaerfan.devaccess.ai.AIProvider;
import com.hamzaerfan.devaccess.dto.AnalysisResponse;
import com.hamzaerfan.devaccess.dto.AnalysisResults;
import com.hamzaerfan.devaccess.dto.AnalysisViolation;
import com.hamzaerfan.devaccess.dto.AnalysisNode;
import com.hamzaerfan.devaccess.dto.ScanDetailResponse;

@Service
public class AIService {

    private final ScanService scanService;
    private final AIProvider aiProvider;

    public AIService(
        ScanService scanService,
        AIProvider aiProvider
    ) {
        this.scanService = scanService;
        this.aiProvider = aiProvider;
    }

    public AIExplanationResponse explainFinding(
        Long scanId,
        String ruleId,
        int nodeIndex,
        String email
    ) {
        ScanDetailResponse scan = scanService.getScanById(scanId, email);

        AnalysisResponse scanResults = scan.getScanResults();

        if (scanResults == null || scanResults.getResults() == null ||
            scanResults.getResults().getViolations() == null) {
            throw new NoSuchElementException("Scan results are unavailable");
        }
        
        AnalysisResults results = scanResults.getResults();

        AnalysisViolation violation = results.getViolations()
            .stream()
            .filter(item -> java.util.Objects.equals(item.getRuleId(), ruleId))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException(
                "Accessibility finding not found: " + ruleId
            ));

        if (
            violation.getNodes() == null ||
            nodeIndex < 0 ||
            nodeIndex >= violation.getNodes().size()
        ) {
            throw new NoSuchElementException(
                "Affected element not found at index: " + nodeIndex
            );
        }

        AnalysisNode node = violation.getNodes().get(nodeIndex);

        return aiProvider.generateExplanation(violation, node);
    }
}