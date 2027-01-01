package com.hamzaerfan.devaccess.ai;

import com.hamzaerfan.devaccess.dto.AnalysisNode;
import com.hamzaerfan.devaccess.dto.AnalysisViolation;
import com.hamzaerfan.devaccess.dto.AIExplanationResponse;

public interface AIProvider {
    
     AIExplanationResponse generateExplanation(
        AnalysisViolation violation,
        AnalysisNode node
    );
}
