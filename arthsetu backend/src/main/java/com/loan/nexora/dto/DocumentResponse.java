package com.loan.nexora.dto;

import com.loan.nexora.entity.DocumentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocumentResponse {
    private Long id;
    private String originalFileName;
    private String contentType;
    private long fileSize;
    private String documentTypeName;
    private DocumentStatus status;
    private LocalDateTime uploadedAt;
}
