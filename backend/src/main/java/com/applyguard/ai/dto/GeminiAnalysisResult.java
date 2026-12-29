package com.applyguard.ai.dto;

import com.applyguard.dto.MismatchDTO;
import java.util.ArrayList;
import java.util.List;

public class GeminiAnalysisResult {
    private boolean aiSuccess = true;
    private List<String> missingInformation = new ArrayList<>();
    private List<MismatchDTO> mismatches = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();
    private List<String> suggestions = new ArrayList<>();
    private List<String> verifiedDocuments = new ArrayList<>();

    public boolean isAiSuccess() { return aiSuccess; }
    public void setAiSuccess(boolean aiSuccess) { this.aiSuccess = aiSuccess; }

    public List<String> getMissingInformation() { return missingInformation; }
    public void setMissingInformation(List<String> missingInformation) { this.missingInformation = missingInformation; }

    public List<MismatchDTO> getMismatches() { return mismatches; }
    public void setMismatches(List<MismatchDTO> mismatches) { this.mismatches = mismatches; }

    public List<String> getWarnings() { return warnings; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings; }

    public List<String> getSuggestions() { return suggestions; }
    public void setSuggestions(List<String> suggestions) { this.suggestions = suggestions; }

    public List<String> getVerifiedDocuments() { return verifiedDocuments; }
    public void setVerifiedDocuments(List<String> verifiedDocuments) { this.verifiedDocuments = verifiedDocuments; }
}
