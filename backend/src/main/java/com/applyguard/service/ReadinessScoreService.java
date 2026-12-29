package com.applyguard.service;

import com.applyguard.model.Severity;
import com.applyguard.model.VerificationResult;
import com.applyguard.model.VerificationStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ReadinessScoreService {

    public int calculateScore(int passedWeightedChecks, int totalWeightedChecks) {
        if (totalWeightedChecks <= 0) {
            return 0;
        }
        double ratio = (double) passedWeightedChecks / totalWeightedChecks;
        int score = (int) Math.round(ratio * 100.0);
        return Math.max(0, Math.min(100, score));
    }

    public VerificationStatus determineStatus(int readinessScore, List<VerificationResult> results) {
        boolean hasCritical = results.stream().anyMatch(r -> r.getSeverity() == Severity.CRITICAL);
        boolean hasHigh = results.stream().anyMatch(r -> r.getSeverity() == Severity.HIGH);

        if (readinessScore < 50 || hasCritical) {
            return hasCritical && readinessScore < 50 ? VerificationStatus.HIGH_RISK : VerificationStatus.NEEDS_CORRECTION;
        }
        if (hasHigh || readinessScore < 85) {
            return VerificationStatus.NEEDS_CORRECTION;
        }
        return VerificationStatus.VERIFIED;
    }
}
