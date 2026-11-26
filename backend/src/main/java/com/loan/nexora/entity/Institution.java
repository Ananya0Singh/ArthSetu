package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "institutions")
@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class Institution {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false) private String name;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private InstitutionType institutionType;
    private String registrationNumber;
    private String address;
    private String city;
    private String district;
    private String state;
    private String pincode;
    private String contactEmail;
    private String contactPhone;
    private Double latitude;
    private Double longitude;
    /** Comma-separated scheme categories served, e.g. "EDUCATION,MICRO_FINANCE,TERM_LOAN" (prototype/configured data). */
    @Column(length = 200) private String supportedCategories;

    @Column(nullable = false) @Builder.Default private boolean active = true;
    @Column(nullable = false, updatable = false) private LocalDateTime createdAt;
    @Column(nullable = false) private LocalDateTime updatedAt;

    @PrePersist protected void onCreate() { createdAt = LocalDateTime.now(); updatedAt = createdAt; }
    @PreUpdate protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}
