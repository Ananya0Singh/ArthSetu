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
    private final com.loan.nexora.service.DocumentVerificationService documentVerificationService;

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

    @GetMapping("/documents/{documentId}/download")
    public ResponseEntity<org.springframework.core.io.Resource> download(@PathVariable Long id, @PathVariable Long documentId) {
        return fileResponse(documentService.downloadForCustomer(id, documentId));
    }

    static ResponseEntity<org.springframework.core.io.Resource> fileResponse(com.loan.nexora.service.DocumentService.DownloadedFile f) {
        return ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        org.springframework.http.ContentDisposition.attachment().filename(f.fileName()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(org.springframework.http.MediaType.parseMediaType(f.contentType()))
                .body(f.resource());
    }

    @GetMapping("/documents")
    public ResponseEntity<List<DocumentResponse>> getUploadedDocuments(@PathVariable Long id) {
        return ResponseEntity.ok(documentService.getUploadedDocuments(id));
    }

    /** Re-runs AI pre-verification for one of the customer's own documents. */
    @PostMapping("/documents/{documentId}/verify")
    public ResponseEntity<com.loan.nexora.dto.DocumentVerificationResponse> verifyDocument(
            @PathVariable Long id, @PathVariable Long documentId) {
        return ResponseEntity.ok(documentVerificationService.verifyDocument(id, documentId));
    }

    @GetMapping("/documents/{documentId}/verification")
    public ResponseEntity<com.loan.nexora.dto.DocumentVerificationResponse> getVerification(
            @PathVariable Long id, @PathVariable Long documentId) {
        return ResponseEntity.ok(documentVerificationService.getVerification(id, documentId));
    }

    @GetMapping("/document-verifications")
    public ResponseEntity<List<com.loan.nexora.dto.DocumentVerificationResponse>> listVerifications(@PathVariable Long id) {
        return ResponseEntity.ok(documentVerificationService.listVerifications(id));
    }
}
