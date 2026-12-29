package com.applyguard.service;

import com.applyguard.ai.document.DocumentExtractionService;
import com.applyguard.config.StorageConfig;
import com.applyguard.dto.DocumentResponse;
import com.applyguard.exception.InvalidFileException;
import com.applyguard.model.Application;
import com.applyguard.model.ApplicationType;
import com.applyguard.model.Document;
import com.applyguard.repository.DocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private DocumentRepository documentRepository;
    @Mock
    private ApplicationService applicationService;
    @Mock
    private StorageConfig storageConfig;
    @Mock
    private DocumentExtractionService extractionService;

    @TempDir
    Path tempDir;

    private DocumentService documentService;

    @BeforeEach
    void setUp() {
        documentService = new DocumentService(documentRepository, applicationService, storageConfig, extractionService);
    }

    @Test
    void uploadDocument_ValidPdf_Success() {
        Application app = new Application();
        app.setId(101L);
        app.setApplicationType(ApplicationType.VISA);

        when(applicationService.getApplicationEntity(101L)).thenReturn(app);
        when(storageConfig.getRootLocation()).thenReturn(tempDir);
        when(extractionService.extractText(any(), any())).thenReturn("PASSPORT NO: Z1234567");
        when(documentRepository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });

        MockMultipartFile file = new MockMultipartFile("file", "passport.pdf", "application/pdf", "dummy pdf".getBytes());
        DocumentResponse response = documentService.uploadDocument(101L, "Passport", file);

        assertEquals(1L, response.getId());
        assertEquals("Passport", response.getDocumentName());
        assertEquals("passport.pdf", response.getFileName());
    }

    @Test
    void uploadDocument_UnsupportedMimeType_ThrowsException() {
        Application app = new Application();
        app.setId(101L);
        when(applicationService.getApplicationEntity(101L)).thenReturn(app);

        MockMultipartFile exeFile = new MockMultipartFile("file", "malware.exe", "application/x-msdownload", "bad".getBytes());
        assertThrows(InvalidFileException.class, () -> documentService.uploadDocument(101L, "Virus", exeFile));
    }
}
