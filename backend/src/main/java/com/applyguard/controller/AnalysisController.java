package com.applyguard.controller;

import com.applyguard.dto.AnalysisResponse;
import com.applyguard.service.AnalysisService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private final AnalysisService analysisService;

    public AnalysisController(AnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    @PostMapping("/{applicationId}")
    public ResponseEntity<AnalysisResponse> startAnalysis(@PathVariable Long applicationId) {
        return ResponseEntity.ok(analysisService.runVerification(applicationId));
    }

    @GetMapping("/{applicationId}")
    public ResponseEntity<AnalysisResponse> getAnalysis(@PathVariable Long applicationId) {
        return ResponseEntity.ok(analysisService.getVerificationResults(applicationId));
    }
}
