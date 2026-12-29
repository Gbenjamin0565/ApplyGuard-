package com.applyguard.validation;

import com.applyguard.ai.dto.GeminiAnalysisResult;
import com.applyguard.dto.MismatchDTO;
import com.applyguard.model.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ValidationService {

    private final ObjectMapper objectMapper;

    public ValidationService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public record ValidationOutcome(
            List<VerificationResult> issues,
            int totalWeightedChecks,
            int passedWeightedChecks
    ) {}

    public ValidationOutcome validate(Application application, List<Document> documents, GeminiAnalysisResult aiResult) {
        List<VerificationResult> issues = new ArrayList<>();
        int totalWeight = 0;
        int passedWeight = 0;

        Map<String, Object> details = parseDetails(application.getDetailsJson());
        Set<String> uploadedDocNames = documents.stream()
                .map(d -> normalize(d.getDocumentName()))
                .collect(Collectors.toSet());

        totalWeight += 15;
        if (isBlank(application.getApplicantName()) || isBlank(application.getEmail())) {
            issues.add(buildIssue(application, IssueType.MISSING_FIELD, "Applicant Identity",
                    "Applicant full name or email address is missing.",
                    "Complete both Applicant Name and Email fields.", Severity.CRITICAL));
        } else {
            passedWeight += 15;
        }

        List<String> requiredFields = getRequiredFieldsForCategory(application.getApplicationType(), details);
        for (String fieldKey : requiredFields) {
            totalWeight += 10;
            Object val = details.get(fieldKey);
            if (val == null || val.toString().isBlank()) {
                String readableField = toReadableLabel(fieldKey);
                issues.add(buildIssue(application, IssueType.MISSING_FIELD, readableField,
                        readableField + " is required for " + application.getApplicationType() + " applications.",
                        "Provide a valid value for " + readableField + ".", Severity.HIGH));
            } else {
                passedWeight += 10;
            }
        }

        List<String> requiredDocs = getRequiredDocumentsForCategory(application.getApplicationType(), details);
        for (String reqDoc : requiredDocs) {
            totalWeight += 15;
            String normalizedReq = normalize(reqDoc);
            boolean present = uploadedDocNames.stream()
                    .anyMatch(uploaded -> uploaded.contains(normalizedReq) || normalizedReq.contains(uploaded));

            if (!present) {
                issues.add(buildIssue(application, IssueType.MISSING_DOCUMENT, reqDoc,
                        "Required document missing: " + reqDoc,
                        "Upload a clear PDF or image copy of your " + reqDoc + ".", Severity.CRITICAL));
            } else {
                passedWeight += 15;
            }
        }

        if (!documents.isEmpty()) {
            totalWeight += 10;
            long readableCount = documents.stream()
                    .filter(d -> d.getExtractedText() != null && d.getExtractedText().trim().length() >= 15)
                    .count();
            if (readableCount == 0) {
                issues.add(buildIssue(application, IssueType.WARNING, "Document Legibility",
                        "Uploaded documents contain very little machine-readable text (possible low-resolution scan).",
                        "Upload high-resolution digital PDFs or sharper scans for complete verification.", Severity.MEDIUM));
            } else {
                passedWeight += 10;
            }
        }

        if (aiResult != null && aiResult.isAiSuccess()) {
            totalWeight += 25;
            int aiDeductions = 0;

            for (MismatchDTO mismatch : aiResult.getMismatches()) {
                aiDeductions += 10;
                issues.add(buildIssue(application, IssueType.DATA_MISMATCH, mismatch.getField(),
                        mismatch.getDetails(),
                        "Reconcile " + mismatch.getField() + " so form entries match supporting documents.",
                        Severity.HIGH));
            }

            for (String missingInfo : aiResult.getMissingInformation()) {
                aiDeductions += 5;
                issues.add(buildIssue(application, IssueType.MISSING_FIELD, "Document Detail",
                        missingInfo,
                        "Ensure the missing detail is clearly visible in your uploaded documents.",
                        Severity.MEDIUM));
            }

            for (String warning : aiResult.getWarnings()) {
                issues.add(buildIssue(application, IssueType.WARNING, "AI Verification Note",
                        warning,
                        "Review this verification warning before final submission.",
                        Severity.LOW));
            }

            for (String suggestion : aiResult.getSuggestions()) {
                issues.add(buildIssue(application, IssueType.ELIGIBILITY_RISK, "AI Recommendation",
                        "Verification improvement recommendation",
                        suggestion,
                        Severity.LOW));
            }

            passedWeight += Math.max(0, 25 - aiDeductions);
        } else if (aiResult != null) {
            for (String warning : aiResult.getWarnings()) {
                issues.add(buildIssue(application, IssueType.WARNING, "System Notice",
                        warning,
                        "Ensure GEMINI_API_KEY is configured and documents contain clear text.",
                        Severity.LOW));
            }
        }

        return new ValidationOutcome(issues, totalWeight, passedWeight);
    }

    private List<String> getRequiredFieldsForCategory(ApplicationType type, Map<String, Object> details) {
        return switch (type) {
            case VISA -> List.of("passportNumber", "destinationCountry", "visaType");
            case BANK_LOAN -> List.of("loanAmount", "annualIncome", "employmentType");
            case EXAM -> List.of("examName", "highestQualification", "rollOrIdNumber");
            case JOB -> List.of("targetRole", "highestQualification", "yearsOfExperience");
            case SCHOLARSHIP -> {
                List<String> fields = new ArrayList<>(List.of("schemeName", "institutionName", "bankAccountNumber"));
                if (isTrue(details.get("incomeCertificateApplicable"))) {
                    fields.add("annualFamilyIncome");
                }
                yield fields;
            }
        };
    }

    private List<String> getRequiredDocumentsForCategory(ApplicationType type, Map<String, Object> details) {
        List<String> docs = new ArrayList<>();
        switch (type) {
            case VISA -> {
                docs.add("Passport");
                docs.add("Bank Statement");
                if (isTrue(details.get("sponsorApplicable"))) {
                    docs.add("Sponsorship Letter");
                }
            }
            case BANK_LOAN -> {
                docs.add("Identity Proof");
                docs.add("Income Proof");
                docs.add("Bank Statement");
            }
            case EXAM -> {
                docs.add("Educational Certificate");
                docs.add("Photograph");
                docs.add("Signature");
                if (isTrue(details.get("categoryCertificateApplicable"))) {
                    docs.add("Category Certificate");
                }
            }
            case JOB -> {
                docs.add("Resume");
                docs.add("Educational Certificate");
                if (isTrue(details.get("experienceRequired"))) {
                    docs.add("Experience Letter");
                }
            }
            case SCHOLARSHIP -> {
                docs.add("Educational Marksheet");
                docs.add("Bank Passbook");
                if (isTrue(details.get("incomeCertificateApplicable"))) {
                    docs.add("Income Certificate");
                }
                if (isTrue(details.get("casteCertificateApplicable"))) {
                    docs.add("Caste Certificate");
                }
            }
        }
        return docs;
    }

    private VerificationResult buildIssue(Application app, IssueType type, String field,
                                          String description, String suggestion, Severity severity) {
        VerificationResult vr = new VerificationResult();
        vr.setApplication(app);
        vr.setIssueType(type);
        vr.setFieldName(field);
        vr.setDescription(description);
        vr.setCorrectionSuggestion(suggestion);
        vr.setSeverity(severity);
        return vr;
    }

    private Map<String, Object> parseDetails(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    private boolean isTrue(Object val) {
        if (val == null) return false;
        if (val instanceof Boolean b) return b;
        return "true".equalsIgnoreCase(val.toString()) || "yes".equalsIgnoreCase(val.toString());
    }

    private boolean isBlank(String val) {
        return val == null || val.trim().isEmpty();
    }

    private String normalize(String input) {
        return input == null ? "" : input.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    private String toReadableLabel(String camelCase) {
        String spaced = camelCase.replaceAll("([a-z])([A-Z])", "$1 $2");
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }
}
