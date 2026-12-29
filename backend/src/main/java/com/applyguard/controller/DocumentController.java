package com.applyguard.controller;

import com.applyguard.dto.DocumentResponse;
import com.applyguard.service.DocumentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping(value = "/upload/{applicationId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentResponse> uploadDocument(
            @PathVariable Long applicationId,
            @RequestParam(value = "documentName", required = false) String documentName,
            @RequestParam("file") MultipartFile file) {
        DocumentResponse response = documentService.uploadDocument(applicationId, documentName, file);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @GetMapping("/{applicationId}")
    public ResponseEntity<List<DocumentResponse>> getDocuments(@PathVariable Long applicationId) {
        return ResponseEntity.ok(documentService.getDocumentsByApplicationId(applicationId));
    }
}
