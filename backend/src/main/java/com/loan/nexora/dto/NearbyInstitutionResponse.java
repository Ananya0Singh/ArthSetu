package com.loan.nexora.dto;

import com.loan.nexora.entity.InstitutionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class NearbyInstitutionResponse {
    private Long id;
    private String name;
    private InstitutionType institutionType;
    private String address;
    private String city;
    private String state;
    private Double latitude;
    private Double longitude;
    private double distanceKm;
    private String contactPhone;
    private String contactEmail;
    private List<String> supportedCategories;
}
