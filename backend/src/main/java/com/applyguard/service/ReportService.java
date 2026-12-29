package com.applyguard.service;

import com.applyguard.dto.AnalysisResponse;
import com.applyguard.dto.MismatchDTO;
import com.applyguard.model.*;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReportService {

    public AnalysisResponse buildAnalysisResponse(Application application, List<VerificationResult> results) {
        AnalysisResponse response = new AnalysisResponse();
        response.setApplicationId(application.getId());
        response.setApplicationType(application.getApplicationType());
        response.setReadinessScore(application.getReadinessScore() != null ? application.getReadinessScore() : 0);
        response.setStatus(application.getStatus());

        for (VerificationResult vr : results) {
            switch (vr.getIssueType()) {
                case MISSING_DOCUMENT -> response.getMissingDocuments().add(vr.getFieldName());
                case DATA_MISMATCH -> response.getMismatches().add(new MismatchDTO(vr.getFieldName(), vr.getDescription()));
                case MISSING_FIELD -> response.getMissingFields().add(
                        vr.getFieldName() != null && !vr.getFieldName().equals("Document Detail")
                                ? vr.getFieldName()
                                : vr.getDescription()
                );
                case WARNING -> response.getWarnings().add(vr.getDescription());
                case ELIGIBILITY_RISK -> {
                    if (vr.getCorrectionSuggestion() != null && !vr.getCorrectionSuggestion().isBlank()) {
                        response.getSuggestions().add(vr.getCorrectionSuggestion());
                    }
                }
            }

            if (vr.getIssueType() != IssueType.ELIGIBILITY_RISK
                    && vr.getCorrectionSuggestion() != null
                    && !vr.getCorrectionSuggestion().isBlank()
                    && !response.getSuggestions().contains(vr.getCorrectionSuggestion())) {
                response.getSuggestions().add(vr.getCorrectionSuggestion());
            }
        }

        return response;
    }
}
