package com.applyguard.service;

import com.applyguard.ai.document.DocumentExtractionService;
import com.applyguard.config.StorageConfig;
import com.applyguard.dto.DocumentResponse;
import com.applyguard.exception.FileStorageException;
import com.applyguard.exception.InvalidFileException;
import com.applyguard.model.Application;
import com.applyguard.model.Document;
import com.applyguard.model.VerificationStatus;
import com.applyguard.repository.DocumentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class DocumentService {

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".pdf", ".jpg", ".jpeg", ".png");
    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024L;

    private final DocumentRepository documentRepository;
    private final ApplicationService applicationService;
    private final StorageConfig storageConfig;
    private final DocumentExtractionService extractionService;

    public DocumentService(DocumentRepository documentRepository,
                           ApplicationService applicationService,
                           StorageConfig storageConfig,
                           DocumentExtractionService extractionService) {
        this.documentRepository = documentRepository;
        this.applicationService = applicationService;
        this.storageConfig = storageConfig;
        this.extractionService = extractionService;
    }

    @Transactional
    public DocumentResponse uploadDocument(Long applicationId, String documentName, MultipartFile file) {
        Application application = applicationService.getApplicationEntity(applicationId);
        validateFile(file);

        String originalFilename = sanitizeFilename(file.getOriginalFilename());
        String extension = getExtension(originalFilename);
        String storedFileName = UUID.randomUUID() + extension;

        Path appDir = storageConfig.getRootLocation().resolve("app_" + applicationId).normalize();
        if (!appDir.startsWith(storageConfig.getRootLocation())) {
            throw new InvalidFileException("Invalid storage path detected.");
        }

        try {
            Files.createDirectories(appDir);
            Path targetPath = appDir.resolve(storedFileName).normalize();
            if (!targetPath.startsWith(appDir)) {
                throw new InvalidFileException("Path traversal attempt blocked.");
            }

            try (InputStream inputStream = file.getInputStream()) {
                Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }

            String extractedText = extractionService.extractText(targetPath, file.getContentType());

            Document document = new Document();
            document.setApplication(application);
            document.setDocumentName(documentName != null && !documentName.isBlank() ? documentName.trim() : originalFilename);
            document.setFileName(originalFilename);
            document.setFilePath(targetPath.toString());
            document.setContentType(file.getContentType());
            document.setFileSize(file.getSize());
            document.setExtractedText(extractedText);
            document.setVerificationStatus(VerificationStatus.PENDING);

            Document saved = documentRepository.save(document);
            return toResponse(saved);

        } catch (IOException ex) {
            throw new FileStorageException("Failed to securely store uploaded document.", ex);
        }
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> getDocumentsByApplicationId(Long applicationId) {
        applicationService.getApplicationEntity(applicationId);
        return documentRepository.findByApplicationId(applicationId).stream()
                .map(this::toResponse)
                .toList();
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("Uploaded file must not be empty.");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new InvalidFileException("File size exceeds the 10MB limit.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase())) {
            throw new InvalidFileException("Unsupported file format. Only PDF, JPG, and PNG files are accepted.");
        }
        String ext = getExtension(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new InvalidFileException("Invalid file extension. Allowed extensions: .pdf, .jpg, .jpeg, .png");
        }
    }

    private String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "document.pdf";
        }
        return Path.of(filename).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.')).toLowerCase();
    }

    public DocumentResponse toResponse(Document doc) {
        DocumentResponse dto = new DocumentResponse();
        dto.setId(doc.getId());
        dto.setApplicationId(doc.getApplication().getId());
        dto.setDocumentName(doc.getDocumentName());
        dto.setFileName(doc.getFileName());
        dto.setContentType(doc.getContentType());
        dto.setFileSize(doc.getFileSize());
        dto.setVerificationStatus(doc.getVerificationStatus());
        dto.setUploadedAt(doc.getUploadedAt());
        return dto;
    }
}
