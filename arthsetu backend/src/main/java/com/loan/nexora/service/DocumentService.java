package com.loan.nexora.service;

import com.loan.nexora.dto.DocumentResponse;
import com.loan.nexora.dto.RequiredDocumentResponse;
import com.loan.nexora.entity.Document;
import com.loan.nexora.entity.LoanApplicationEntity;
import com.loan.nexora.entity.RequiredDocument;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.DocumentRepository;
import com.loan.nexora.repository.RequiredDocumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Handles both the "what documents do I need" checklist (backed by
 * RequiredDocument, the LoanScheme-level master list) and the actual
 * customer file uploads (backed by Document).
 *
 * Storage is local disk for now (Section 20), but kept behind this
 * service so it can be swapped for cloud/object storage later without
 * touching controllers or other services.
 */
@Service
@RequiredArgsConstructor
public class DocumentService {

    private final LoanApplicationService loanApplicationService;
    private final RequiredDocumentRepository requiredDocumentRepository;
    private final DocumentRepository documentRepository;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    // ---------- Required documents checklist ----------

    public List<RequiredDocumentResponse> getRequiredDocuments(Long applicationId) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);

        // A draft application may not have a scheme selected yet (Phase 3
        // revision) — there's no scheme-specific checklist to show until it does.
        if (application.getLoanScheme() == null) {
            return List.of();
        }

        Set<Long> uploadedRequiredDocIds = documentRepository.findByApplication(application).stream()
                .map(Document::getDocumentType)
                .filter(dt -> dt != null)
                .map(RequiredDocument::getId)
                .collect(Collectors.toSet());

        return requiredDocumentRepository.findByLoanScheme(application.getLoanScheme()).stream()
                .map(rd -> RequiredDocumentResponse.builder()
                        .id(rd.getId())
                        .documentName(rd.getDocumentName())
                        .mandatory(rd.isMandatory())
                        .uploaded(uploadedRequiredDocIds.contains(rd.getId()))
                        .build())
                .toList();
    }

    // ---------- Uploaded documents ----------

    @Transactional
    public DocumentResponse uploadDocument(Long applicationId, Long documentTypeId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please attach a file to upload");
        }

        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);

        if (application.getLoanScheme() == null) {
            throw new BadRequestException("Please select a scheme before uploading documents");
        }

        RequiredDocument documentType = null;
        if (documentTypeId != null) {
            documentType = requiredDocumentRepository.findById(documentTypeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Required document type not found: " + documentTypeId));

            if (!documentType.getLoanScheme().getId().equals(application.getLoanScheme().getId())) {
                throw new BadRequestException("This document type does not apply to this application's loan scheme");
            }
        }

        try {
            Path applicationDir = Paths.get(uploadDir, String.valueOf(application.getId())).toAbsolutePath();
            Files.createDirectories(applicationDir);

            String originalFileName = Path.of(file.getOriginalFilename() != null
                    ? file.getOriginalFilename() : "document").getFileName().toString();
            String storedFileName = UUID.randomUUID() + "_" + originalFileName;
            Path targetPath = applicationDir.resolve(storedFileName);

            try (InputStream in = file.getInputStream()) {
                Files.copy(in, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }

            Document document = Document.builder()
                    .application(application)
                    .documentType(documentType)
                    .originalFileName(originalFileName)
                    .storedFileName(storedFileName)
                    .filePath(targetPath.toString())
                    .contentType(file.getContentType() != null ? file.getContentType() : "application/octet-stream")
                    .fileSize(file.getSize())
                    .build();

            Document saved = documentRepository.save(document);
            return toResponse(saved);

        } catch (IOException e) {
            throw new RuntimeException("Failed to store uploaded file", e);
        }
    }

    public List<DocumentResponse> getUploadedDocuments(Long applicationId) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);
        return documentRepository.findByApplication(application).stream()
                .map(this::toResponse)
                .toList();
    }

    private DocumentResponse toResponse(Document doc) {
        return DocumentResponse.builder()
                .id(doc.getId())
                .originalFileName(doc.getOriginalFileName())
                .contentType(doc.getContentType())
                .fileSize(doc.getFileSize())
                .documentTypeName(doc.getDocumentType() != null ? doc.getDocumentType().getDocumentName() : null)
                .status(doc.getStatus())
                .uploadedAt(doc.getUploadedAt())
                .build();
    }
}
