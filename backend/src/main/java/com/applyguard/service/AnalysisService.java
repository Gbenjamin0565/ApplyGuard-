package com.applyguard.service;

import com.applyguard.ai.dto.GeminiAnalysisResult;
import com.applyguard.ai.service.GeminiService;
import com.applyguard.dto.AnalysisResponse;
import com.applyguard.model.*;
import com.applyguard.repository.ApplicationRepository;
import com.applyguard.repository.DocumentRepository;
import com.applyguard.repository.VerificationResultRepository;
import com.applyguard.validation.ValidationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AnalysisService {

    private final ApplicationService applicationService;
    private final ApplicationRepository applicationRepository;
    private final DocumentRepository documentRepository;
    private final VerificationResultRepository verificationResultRepository;
    private final GeminiService geminiService;
    private final ValidationService validationService;
    private final ReadinessScoreService readinessScoreService;
    private final ReportService reportService;

    public AnalysisService(ApplicationService applicationService,
                           ApplicationRepository applicationRepository,
                           DocumentRepository documentRepository,
                           VerificationResultRepository verificationResultRepository,
                           GeminiService geminiService,
                           ValidationService validationService,
                           ReadinessScoreService readinessScoreService,
                           ReportService reportService) {
        this.applicationService = applicationService;
        this.applicationRepository = applicationRepository;
        this.documentRepository = documentRepository;
        this.verificationResultRepository = verificationResultRepository;
        this.geminiService = geminiService;
        this.validationService = validationService;
        this.readinessScoreService = readinessScoreService;
        this.reportService = reportService;
    }

    @Transactional
    public AnalysisResponse runVerification(Long applicationId) {
        Application application = applicationService.getApplicationEntity(applicationId);
        List<Document> documents = documentRepository.findByApplicationId(applicationId);

        verificationResultRepository.deleteByApplicationId(applicationId);

        GeminiAnalysisResult aiResult = geminiService.analyzeApplication(application, documents);
        ValidationService.ValidationOutcome outcome = validationService.validate(application, documents, aiResult);

        int score = readinessScoreService.calculateScore(outcome.passedWeightedChecks(), outcome.totalWeightedChecks());
        VerificationStatus overallStatus = readinessScoreService.determineStatus(score, outcome.issues());

        for (Document doc : documents) {
            boolean hasText = doc.getExtractedText() != null && !doc.getExtractedText().isBlank();
            doc.setVerificationStatus(hasText ? VerificationStatus.VERIFIED : VerificationStatus.NEEDS_CORRECTION);
        }
        documentRepository.saveAll(documents);

        List<VerificationResult> savedResults = verificationResultRepository.saveAll(outcome.issues());
        application.setReadinessScore(score);
        application.setStatus(overallStatus);
        applicationRepository.save(application);

        return reportService.buildAnalysisResponse(application, savedResults);
    }

    @Transactional(readOnly = true)
    public AnalysisResponse getVerificationResults(Long applicationId) {
        Application application = applicationService.getApplicationEntity(applicationId);
        List<VerificationResult> results = verificationResultRepository.findByApplicationId(applicationId);
        return reportService.buildAnalysisResponse(application, results);
    }
}
