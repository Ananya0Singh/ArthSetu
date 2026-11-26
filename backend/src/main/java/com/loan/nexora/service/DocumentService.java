package com.loan.nexora.service;

import com.loan.nexora.dto.DocumentResponse;
import com.loan.nexora.dto.RequiredDocumentResponse;
import com.loan.nexora.entity.Document;
import com.loan.nexora.entity.DocumentVerificationStatus;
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
    private final RequiredDocumentResolver requiredDocumentResolver;
    private final DocumentVerificationService documentVerificationService;
    private final com.loan.nexora.repository.DocumentVerificationRepository documentVerificationRepository;
    private final ApplicationDocumentGate applicationDocumentGate;
    private final ApplicationHistoryService applicationHistoryService;
    private final OfficerAccessService officerAccessService;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    // ---------- Required documents checklist ----------

    @Transactional(readOnly = true)
    public List<RequiredDocumentResponse> getRequiredDocuments(Long applicationId) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);

        // A draft application may not have a scheme selected yet (Phase 3
        // revision) — there's no scheme-specific checklist to show until it does.
        if (application.getLoanScheme() == null) {
            return List.of();
        }

        // Only the CURRENT (latest) upload per slot counts; an officer-rejected / re-upload-requested file does not.
        java.util.Map<Long, Document> current = applicationDocumentGate.currentDocuments(application);
        java.util.Map<Long, DocumentVerificationStatus> latestStatus = new java.util.HashMap<>();
        current.forEach((slotId, doc) -> documentVerificationRepository.findByDocument(doc)
                .ifPresent(v -> latestStatus.put(slotId, v.getVerificationStatus())));
        Set<Long> uploadedRequiredDocIds = current.entrySet().stream()
                .filter(e -> ApplicationDocumentGate.isUsable(e.getValue()))
                .map(java.util.Map.Entry::getKey).collect(Collectors.toSet());

        return requiredDocumentResolver.resolve(application).stream()
                .map(rd -> RequiredDocumentResponse.builder()
                        .id(rd.getId())
                        .documentName(rd.getDocumentName())
                        .mandatory(rd.isMandatory())
                        .uploaded(uploadedRequiredDocIds.contains(rd.getId()))
                        .requiredBecause(rd.getRequiredWhenAnswerKey() == null ? null
                                : rd.getRequiredWhenAnswerKey() + " = " + rd.getRequiredWhenAnswerValue())
                        .aiVerificationStatus(latestStatus.get(rd.getId()))
                        .build())
                .toList();
    }

    // ---------- Uploaded documents ----------

    @Transactional
    public DocumentResponse uploadDocument(Long applicationId, Long documentTypeId, MultipartFile file) {
        // Validate FIRST (size, extension, MIME, magic bytes, name sanitising) - nothing is stored before this passes.
        String safeName = DocumentFileValidator.validate(file);

        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);
        if (application.getStatus() != com.loan.nexora.entity.ApplicationStatus.DRAFT
                && application.getStatus() != com.loan.nexora.entity.ApplicationStatus.PENDING_DOCUMENTS
                && application.getStatus() != com.loan.nexora.entity.ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED) {
            throw new BadRequestException("Documents cannot be uploaded in the application's current status");
        }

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
            if (requiredDocumentResolver.resolve(application).stream().noneMatch(rd -> rd.getId().equals(documentTypeId))) {
                throw new BadRequestException("This document is not required for your application");
            }
        }

        try {
            Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path applicationDir = root.resolve(String.valueOf(application.getId())).normalize();
            if (!applicationDir.startsWith(root)) throw new BadRequestException("Invalid upload location");
            Files.createDirectories(applicationDir);

            String originalFileName = safeName; // sanitised display name only; never used as a path
            String ext = safeName.substring(safeName.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.ROOT);
            String storedFileName = UUID.randomUUID() + "." + ext; // server-generated
            Path targetPath = applicationDir.resolve(storedFileName).normalize();
            if (!targetPath.startsWith(applicationDir)) throw new BadRequestException("Invalid upload location");

            try (InputStream in = file.getInputStream()) {
                Files.copy(in, targetPath);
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
            applicationHistoryService.record(application, "DOCUMENT_UPLOADED", application.getStatus(), application.getStatus(),
                    "Document uploaded: " + (documentType != null ? documentType.getDocumentName() : originalFileName), application.getUser());
            // Synchronous AI pre-verification. Never throws: the upload stays successful whatever happens.
            documentVerificationService.runSafely(saved);
            return toResponse(saved, true);

        } catch (IOException e) {
            throw new IllegalStateException("Failed to store uploaded file");
        }
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> getUploadedDocuments(Long applicationId) {
        LoanApplicationEntity application = loanApplicationService.findOwnedOrThrow(applicationId);
        java.util.Set<Long> currentIds = applicationDocumentGate.currentDocuments(application).values().stream()
                .map(Document::getId).collect(Collectors.toSet());
        return documentRepository.findByApplication(application).stream()
                .sorted(java.util.Comparator.comparing(Document::getId).reversed())
                .map(d -> toResponse(d, d.getDocumentType() == null || currentIds.contains(d.getId())))
                .toList();
    }

    private DocumentResponse toResponse(Document doc, boolean current) {
        com.loan.nexora.entity.DocumentVerification ver = documentVerificationRepository.findByDocument(doc).orElse(null);
        return DocumentResponse.builder()
                .aiVerificationStatus(ver != null ? ver.getVerificationStatus() : null)
                .officerDecision(ver != null ? ver.getOfficerDecision() : null)
                .officerRemarks(ver != null ? ver.getOfficerRemarks() : null)
                .current(current)
                .id(doc.getId())
                .originalFileName(doc.getOriginalFileName())
                .contentType(doc.getContentType())
                .fileSize(doc.getFileSize())
                .documentTypeName(doc.getDocumentType() != null ? doc.getDocumentType().getDocumentName() : null)
                .status(doc.getStatus())
                .uploadedAt(doc.getUploadedAt())
                .build();
    }

    // ---------- Authorized download ----------

    public record DownloadedFile(org.springframework.core.io.Resource resource, String fileName, String contentType) {}

    /** Customer download of their own document. */
    @Transactional(readOnly = true)
    public DownloadedFile downloadForCustomer(Long applicationId, Long documentId) {
        LoanApplicationEntity app = loanApplicationService.findOwnedOrThrow(applicationId);
        return load(app, documentId);
    }

    /** Officer/admin download; the officer must be allowed to view the application. */
    @Transactional(readOnly = true)
    public DownloadedFile downloadForOfficer(Long applicationId, Long documentId) {
        LoanApplicationEntity app = officerAccessService.forView(applicationId);
        return load(app, documentId);
    }

    private DownloadedFile load(LoanApplicationEntity app, Long documentId) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + documentId));
        if (!doc.getApplication().getId().equals(app.getId())) throw new ResourceNotFoundException("Document not found: " + documentId);
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path file = Paths.get(doc.getFilePath()).toAbsolutePath().normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) throw new ResourceNotFoundException("Document file not available");
        return new DownloadedFile(new org.springframework.core.io.FileSystemResource(file), doc.getOriginalFileName(), doc.getContentType());
    }
}
