package com.loan.nexora.dto;

import com.loan.nexora.entity.InstitutionType;
import jakarta.validation.constraints.*;
import lombok.*;

@Data @NoArgsConstructor @AllArgsConstructor
public class InstitutionRequest {
    @NotBlank @Size(max = 200) private String name;
    @NotNull private InstitutionType institutionType;
    @Size(max = 80) private String registrationNumber;
    @Size(max = 300) private String address;
    @Size(max = 80) private String city;
    @Size(max = 80) private String district;
    @Size(max = 80) private String state;
    @Pattern(regexp = "^$|^[0-9]{6}$", message = "Pincode must be 6 digits") private String pincode;
    @Email private String contactEmail;
    @Size(max = 20) private String contactPhone;
    @DecimalMin("-90") @DecimalMax("90") private Double latitude;
    @DecimalMin("-180") @DecimalMax("180") private Double longitude;
    @Size(max = 200) private String supportedCategories;
    private Boolean active;
}
