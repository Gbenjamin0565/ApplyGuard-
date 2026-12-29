package com.applyguard.service;

import com.applyguard.dto.ApplicationRequest;
import com.applyguard.dto.ApplicationResponse;
import com.applyguard.exception.ResourceNotFoundException;
import com.applyguard.model.Application;
import com.applyguard.model.VerificationStatus;
import com.applyguard.repository.ApplicationRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;

@Service
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final ObjectMapper objectMapper;

    public ApplicationService(ApplicationRepository applicationRepository, ObjectMapper objectMapper) {
        this.applicationRepository = applicationRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ApplicationResponse createApplication(ApplicationRequest request) {
        Application application = new Application();
        application.setApplicantName(request.getApplicantName().trim());
        application.setEmail(request.getEmail().trim());
        application.setPhone(request.getPhone() != null ? request.getPhone().trim() : null);
        application.setDateOfBirth(request.getDateOfBirth());
        application.setApplicationType(request.getApplicationType());
        application.setApplicationDate(LocalDateTime.now());
        application.setStatus(VerificationStatus.PENDING);
        application.setReadinessScore(0);

        if (request.getDetails() != null) {
            try {
                application.setDetailsJson(objectMapper.writeValueAsString(request.getDetails()));
            } catch (Exception e) {
                throw new IllegalArgumentException("Invalid application details structure.");
            }
        }

        Application saved = applicationRepository.save(application);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse getApplicationById(Long id) {
        Application application = getApplicationEntity(id);
        return toResponse(application);
    }

    public Application getApplicationEntity(Long id) {
        return applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + id));
    }

    public ApplicationResponse toResponse(Application app) {
        ApplicationResponse response = new ApplicationResponse();
        response.setId(app.getId());
        response.setApplicantName(app.getApplicantName());
        response.setEmail(app.getEmail());
        response.setPhone(app.getPhone());
        response.setDateOfBirth(app.getDateOfBirth());
        response.setApplicationType(app.getApplicationType());
        response.setApplicationDate(app.getApplicationDate());
        response.setReadinessScore(app.getReadinessScore());
        response.setStatus(app.getStatus());

        if (app.getDetailsJson() != null && !app.getDetailsJson().isBlank()) {
            try {
                Map<String, Object> map = objectMapper.readValue(app.getDetailsJson(), new TypeReference<>() {});
                response.setDetails(map);
            } catch (Exception e) {
                response.setDetails(Collections.emptyMap());
            }
        } else {
            response.setDetails(Collections.emptyMap());
        }
        return response;
    }
}
