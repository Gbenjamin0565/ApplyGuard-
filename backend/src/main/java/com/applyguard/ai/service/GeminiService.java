package com.applyguard.ai.service;

import com.applyguard.ai.dto.GeminiAnalysisResult;
import com.applyguard.config.GeminiConfig;
import com.applyguard.dto.MismatchDTO;
import com.applyguard.model.Application;
import com.applyguard.model.Document;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class GeminiService {

    private static final Logger log = LoggerFactory.getLogger(GeminiService.class);

    private final RestClient geminiRestClient;
    private final GeminiConfig geminiConfig;
    private final ObjectMapper objectMapper;

    public GeminiService(RestClient geminiRestClient, GeminiConfig geminiConfig, ObjectMapper objectMapper) {
        this.geminiRestClient = geminiRestClient;
        this.geminiConfig = geminiConfig;
        this.objectMapper = objectMapper;
    }

    public GeminiAnalysisResult analyzeApplication(Application application, List<Document> documents) {
        GeminiAnalysisResult fallback = new GeminiAnalysisResult();

        if (!geminiConfig.isConfigured()) {
            log.warn("GEMINI_API_KEY is not configured; falling back to rule-based verification.");
            fallback.setAiSuccess(false);
            fallback.getWarnings().add("AI deep document analysis skipped because GEMINI_API_KEY is not configured.");
            return fallback;
        }

        boolean hasExtractedText = documents.stream()
                .anyMatch(d -> d.getExtractedText() != null && !d.getExtractedText().isBlank());

        if (documents.isEmpty() || !hasExtractedText) {
            fallback.setAiSuccess(false);
            fallback.getWarnings().add("No readable text could be extracted from uploaded files for AI content cross-checking.");
            return fallback;
        }

        String prompt = buildCategoryPrompt(application, documents);

        try {
            Map<String, Object> requestBody = Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                    "generationConfig", Map.of(
                            "responseMimeType", "application/json",
                            "temperature", 0.1
                    )
            );

            String rawResponse = geminiRestClient.post()
                    .uri("/{model}:generateContent?key={key}", geminiConfig.getModel(), geminiConfig.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            return parseGeminiResponse(rawResponse);

        } catch (Exception ex) {
            log.error("Gemini API call failed for application {}: {}", application.getId(), ex.getMessage());
            fallback.setAiSuccess(false);
            fallback.getWarnings().add("AI verification service is temporarily unavailable; results reflect deterministic rule checks.");
            return fallback;
        }
    }

    private GeminiAnalysisResult parseGeminiResponse(String rawResponse) {
        GeminiAnalysisResult result = new GeminiAnalysisResult();
        try {
            JsonNode root = objectMapper.readTree(rawResponse);
            JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");

            if (textNode.isMissingNode() || textNode.asText().isBlank()) {
                result.setAiSuccess(false);
                result.getWarnings().add("AI returned an empty analysis payload.");
                return result;
            }

            String cleanedJson = stripMarkdownFences(textNode.asText());
            JsonNode aiJson = objectMapper.readTree(cleanedJson);

            readStringArray(aiJson.path("missingInformation"), result.getMissingInformation());
            readStringArray(aiJson.path("warnings"), result.getWarnings());
            readStringArray(aiJson.path("suggestions"), result.getSuggestions());
            readStringArray(aiJson.path("verifiedDocuments"), result.getVerifiedDocuments());

            JsonNode mismatchesNode = aiJson.path("mismatches");
            if (mismatchesNode.isArray()) {
                for (JsonNode item : mismatchesNode) {
                    String field = item.path("field").asText("Document Field");
                    String details = item.path("details").asText("");
                    if (!details.isBlank()) {
                        result.getMismatches().add(new MismatchDTO(field, details));
                    }
                }
            }
            return result;

        } catch (Exception ex) {
            log.warn("Failed to parse Gemini JSON output: {}", ex.getMessage());
            result.setAiSuccess(false);
            result.getWarnings().add("AI response format could not be validated; fallback validation applied.");
            return result;
        }
    }

    private String buildCategoryPrompt(Application app, List<Document> documents) {
        String categoryFocus = switch (app.getApplicationType()) {
            case VISA -> "Check passport number consistency, passport validity (>6 months), name spelling across passport/forms, date of birth, travel dates, and financial sufficiency.";
            case BANK_LOAN -> "Verify applicant name, PAN/tax ID consistency, monthly/annual income figures across salary slips/ITR/bank statements, employer name, and loan amount alignment.";
            case EXAM -> "Verify candidate name, date of birth, parent name, roll/registration numbers, qualifying exam marks/percentage, and photograph/signature document presence.";
            case JOB -> "Check candidate name, contact details, degree/graduation year consistency between form and resume/transcripts, work experience dates, and stated eligibility skills.";
            case SCHOLARSHIP -> "Verify student name, institution name, academic percentage/CGPA, annual family income alignment with scheme cap, caste/category certificate validity (if applicable), and bank account details.";
        };

        StringBuilder docSection = new StringBuilder();
        for (Document doc : documents) {
            String text = doc.getExtractedText() == null ? "[No text extracted]" : doc.getExtractedText();
            if (text.length() > 4000) {
                text = text.substring(0, 4000) + "... [truncated]";
            }
            docSection.append("--- DOCUMENT: ").append(doc.getDocumentName())
                    .append(" (File: ").append(doc.getFileName()).append(") ---\n")
                    .append(text).append("\n\n");
        }

        return """
                You are ApplyGuard AI, a strict pre-submission application verification assistant.
                Analyze the applicant's submitted form data against their extracted document text.
                Do NOT guarantee approval or make authoritative legal/official eligibility rulings; highlight potential rejection risks, discrepancies, and missing details.

                APPLICATION CATEGORY: %s
                CATEGORY VERIFICATION FOCUS: %s

                APPLICANT FORM DATA:
                - Name: %s
                - Email: %s
                - Phone: %s
                - Date of Birth: %s
                - Additional Details JSON: %s

                UPLOADED DOCUMENTS TEXT:
                %s

                Return ONLY valid JSON matching this exact schema:
                {
                  "missingInformation": ["string"],
                  "mismatches": [
                    { "field": "string", "details": "string" }
                  ],
                  "warnings": ["string"],
                  "suggestions": ["string"],
                  "verifiedDocuments": ["string"]
                }
                """.formatted(
                app.getApplicationType(),
                categoryFocus,
                app.getApplicantName(),
                app.getEmail(),
                app.getPhone() != null ? app.getPhone() : "Not provided",
                app.getDateOfBirth() != null ? app.getDateOfBirth() : "Not provided",
                app.getDetailsJson() != null ? app.getDetailsJson() : "{}",
                docSection
        );
    }

    private void readStringArray(JsonNode node, List<String> target) {
        if (node != null && node.isArray()) {
            for (JsonNode element : node) {
                String val = element.asText().trim();
                if (!val.isBlank()) {
                    target.add(val);
                }
            }
        }
    }

    private String stripMarkdownFences(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```(?:json)?\\s*", "");
            trimmed = trimmed.replaceFirst("\\s*```$", "");
        }
        return trimmed.trim();
    }
}
