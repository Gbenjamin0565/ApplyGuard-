package com.applyguard.dto;

import com.applyguard.model.ApplicationType;
import com.applyguard.model.VerificationStatus;
import java.util.ArrayList;
import java.util.List;

public class AnalysisResponse {
    private Long applicationId;
    private ApplicationType applicationType;
    private Integer readinessScore;
    private VerificationStatus status;
    private List<String> missingDocuments = new ArrayList<>();
    private List<MismatchDTO> mismatches = new ArrayList<>();
    private List<String> missingFields = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
    private List<String> suggestions = new ArrayList<>();

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }

    public ApplicationType getApplicationType() { return applicationType; }
    public void setApplicationType(ApplicationType applicationType) { this.applicationType = applicationType; }

    public Integer getReadinessScore() { return readinessScore; }
    public void setReadinessScore(Integer readinessScore) { this.readinessScore = readinessScore; }

    public VerificationStatus getStatus() { return status; }
    public void setStatus(VerificationStatus status) { this.status = status; }

    public List<String> getMissingDocuments() { return missingDocuments; }
    public void setMissingDocuments(List<String> missingDocuments) { this.missingDocuments = missingDocuments; }

    public List<MismatchDTO> getMismatches() { return mismatches; }
    public void setMismatches(List<MismatchDTO> mismatches) { this.mismatches = mismatches; }

    public List<String> getMissingFields() { return missingFields; }
    public void setMissingFields(List<String> missingFields) { this.missingFields = missingFields; }

    public List<String> getWarnings() { return warnings; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings; }

    public List<String> getSuggestions() { return suggestions; }
    public void setSuggestions(List<String> suggestions) { this.suggestions = suggestions; }
}
