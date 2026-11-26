package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * AI PRE-VERIFICATION result for one uploaded Document (not bank/KYC verification). One row per
 * document; re-running verification updates it. The loan officer's final decision is stored in the
 * officer* fields and is independent of the AI result.
 */
@Entity
@Table(name = "document_verifications")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false, unique = true)
    private Document document;

    @Column(length = 100)
    private String expectedDocumentType;

    @Column(length = 100)
    private String detectedDocumentType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private DocumentVerificationStatus verificationStatus = DocumentVerificationStatus.PENDING;

    private Boolean readable;
    private Boolean correctDocumentType;
    private Boolean requiredFieldsPresent;

    /** Redacted OCR/PDF text (identifier numbers masked), capped in length. Officer-only. */
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String extractedText;

    /** Method used to read the file: PDF_TEXT, OCR, or NONE. */
    @Column(length = 30)
    private String extractionMethod;

    /** JSON object (field -> value). Officer-only. */
    @Lob
    @Column(columnDefinition = "TEXT")
    private String extractedDataJson;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String missingFieldsJson;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String issuesJson;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String warningsJson;

    private LocalDate expiryDate;
    private Boolean expired;

    private Double aiConfidence;

    @Column(length = 1000)
    private String verificationSummary;

    // ---- Officer's final document-level decision (independent of AI) ----
    @Enumerated(EnumType.STRING)
    private OfficerDocumentDecision officerDecision;

    @Column(length = 1000)
    private String officerRemarks;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "officer_user_id")
    private User officerReviewedBy;

    private LocalDateTime officerReviewedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    private LocalDateTime verifiedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
        if (verificationStatus == null) verificationStatus = DocumentVerificationStatus.PENDING;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
