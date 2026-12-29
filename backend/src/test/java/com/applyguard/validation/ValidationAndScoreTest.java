package com.applyguard.validation;

import com.applyguard.ai.dto.GeminiAnalysisResult;
import com.applyguard.dto.MismatchDTO;
import com.applyguard.model.*;
import com.applyguard.service.ReadinessScoreService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ValidationAndScoreTest {

    private ValidationService validationService;
    private ReadinessScoreService scoreService;

    @BeforeEach
    void setUp() {
        validationService = new ValidationService(new ObjectMapper());
        scoreService = new ReadinessScoreService();
    }

    @Test
    void validate_MissingIncomeCertificateAndNameMismatch_DetectsIssuesAndCalculatesScore() {
        Application app = new Application();
        app.setId(101L);
        app.setApplicantName("Aarav Sharma");
        app.setEmail("aarav@example.com");
        app.setApplicationType(ApplicationType.SCHOLARSHIP);
        app.setDetailsJson("{\"schemeName\":\"Merit\",\"institutionName\":\"IITM\",\"bankAccountNumber\":\"123456\",\"incomeCertificateApplicable\":true,\"annualFamilyIncome\":\"200000\"}");

        Document marksheet = new Document();
        marksheet.setDocumentName("Educational Marksheet");
        marksheet.setExtractedText("Student Name: Aarav S. Marks: 92%");

        GeminiAnalysisResult aiResult = new GeminiAnalysisResult();
        aiResult.getMismatches().add(new MismatchDTO("Applicant Name", "Name mismatch between form and marksheet"));

        ValidationService.ValidationOutcome outcome = validationService.validate(app, List.of(marksheet), aiResult);
        int score = scoreService.calculateScore(outcome.passedWeightedChecks(), outcome.totalWeightedChecks());
        VerificationStatus status = scoreService.determineStatus(score, outcome.issues());

        assertTrue(score < 100);
        assertEquals(VerificationStatus.NEEDS_CORRECTION, status);
        assertTrue(outcome.issues().stream().anyMatch(i -> i.getIssueType() == IssueType.MISSING_DOCUMENT));
        assertTrue(outcome.issues().stream().anyMatch(i -> i.getIssueType() == IssueType.DATA_MISMATCH));
    }
}
