package com.applyguard.service;

import com.applyguard.dto.ApplicationRequest;
import com.applyguard.dto.ApplicationResponse;
import com.applyguard.exception.ResourceNotFoundException;
import com.applyguard.model.Application;
import com.applyguard.model.ApplicationType;
import com.applyguard.model.VerificationStatus;
import com.applyguard.repository.ApplicationRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock
    private ApplicationRepository applicationRepository;

    private ApplicationService applicationService;

    @BeforeEach
    void setUp() {
        applicationService = new ApplicationService(applicationRepository, new ObjectMapper());
    }

    @Test
    void createApplication_Success() {
        ApplicationRequest request = new ApplicationRequest();
        request.setApplicantName("Aarav Sharma");
        request.setEmail("aarav@example.com");
        request.setPhone("+91-9876543210");
        request.setApplicationType(ApplicationType.SCHOLARSHIP);
        request.setDetails(Map.of("schemeName", "Merit Scholarship"));

        when(applicationRepository.save(any(Application.class))).thenAnswer(inv -> {
            Application app = inv.getArgument(0);
            app.setId(101L);
            return app;
        });

        ApplicationResponse response = applicationService.createApplication(request);

        assertEquals(101L, response.getId());
        assertEquals("Aarav Sharma", response.getApplicantName());
        assertEquals(ApplicationType.SCHOLARSHIP, response.getApplicationType());
        assertEquals(VerificationStatus.PENDING, response.getStatus());
    }

    @Test
    void getApplicationById_NotFound_ThrowsException() {
        when(applicationRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> applicationService.getApplicationById(999L));
    }
}
