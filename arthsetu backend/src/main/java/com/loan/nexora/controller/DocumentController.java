package com.loan.nexora.controller;

import com.loan.nexora.dto.DocumentResponse;
import com.loan.nexora.dto.RequiredDocumentResponse;
import com.loan.nexora.service.DocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/applications/{id}")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @GetMapping("/required-documents")
    public ResponseEntity<List<RequiredDocumentResponse>> getRequiredDocuments(@PathVariable Long id) {
        return ResponseEntity.ok(documentService.getRequiredDocuments(id));
    }

    @PostMapping(value = "/documents", consumes = "multipart/form-data")
    public ResponseEntity<DocumentResponse> uploadDocument(
            @PathVariable Long id,
            @RequestParam(required = false) Long documentTypeId,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(documentService.uploadDocument(id, documentTypeId, file));
    }

    @GetMapping("/documents")
    public ResponseEntity<List<DocumentResponse>> getUploadedDocuments(@PathVariable Long id) {
        return ResponseEntity.ok(documentService.getUploadedDocuments(id));
    }
}
