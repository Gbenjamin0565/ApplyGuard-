package com.applyguard.ai;

import com.applyguard.ai.dto.GeminiAnalysisResult;
import com.applyguard.ai.service.GeminiService;
import com.applyguard.config.GeminiConfig;
import com.applyguard.model.Application;
import com.applyguard.model.ApplicationType;
import com.applyguard.model.Document;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GeminiServiceTest {

    @Test
    void analyzeApplication_MissingApiKey_GracefulFallback() {
        RestClient restClient = mock(RestClient.class);
        GeminiConfig config = mock(GeminiConfig.class);
        when(config.isConfigured()).thenReturn(false);

        GeminiService geminiService = new GeminiService(restClient, config, new ObjectMapper());

        Application app = new Application();
        app.setId(1L);
        app.setApplicationType(ApplicationType.JOB);

        Document doc = new Document();
        doc.setDocumentName("Resume");
        doc.setExtractedText("Java Developer with 3 years experience");

        GeminiAnalysisResult result = geminiService.analyzeApplication(app, List.of(doc));

        assertFalse(result.isAiSuccess());
        assertFalse(result.getWarnings().isEmpty());
    }
}
