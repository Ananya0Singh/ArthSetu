package com.loan.nexora.dto;

import com.loan.nexora.entity.InstitutionType;
import lombok.*;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class InstitutionDetailResponse {
    private Long id;
    private String name;
    private InstitutionType institutionType;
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
    private String supportedCategories;
    private boolean active;
    private long officerCount;
}
