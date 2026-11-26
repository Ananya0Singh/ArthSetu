package com.loan.nexora.service;

import com.loan.nexora.dto.UpdateProfileRequest;
import com.loan.nexora.dto.UserProfileResponse;
import com.loan.nexora.entity.User;
import com.loan.nexora.exception.DuplicateResourceException;
import com.loan.nexora.repository.UserRepository;
import com.loan.nexora.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    public UserProfileResponse getMyProfile() {
        return toResponse(authenticatedUserProvider.getCurrentUser());
    }

    @Transactional
    public UserProfileResponse updateMyProfile(UpdateProfileRequest request) {
        User currentUser = authenticatedUserProvider.getCurrentUser();
        // Re-fetch within the transaction so changes persist reliably.
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists"));

        if (!user.getEmail().equalsIgnoreCase(request.getEmail())
                && userRepository.existsByEmailIgnoreCase(request.getEmail().trim())) {
            throw new DuplicateResourceException("An account with this email already exists");
        }
        if (!user.getPhone().equals(request.getPhone())
                && userRepository.existsByPhone(request.getPhone())) {
            throw new DuplicateResourceException("An account with this phone number already exists");
        }

        // id, role and password are intentionally never touched here.
        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
        user.setPhone(request.getPhone());
        if (request.getDateOfBirth() != null) {
            user.setDateOfBirth(request.getDateOfBirth());
        }
        if (request.getAddress() != null) {
            user.setAddress(request.getAddress());
        }
        if (request.getEmploymentType() != null) {
            user.setEmploymentType(request.getEmploymentType());
        }

        User saved = userRepository.save(user);
        return toResponse(saved);
    }

    private UserProfileResponse toResponse(User user) {
        return UserProfileResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .dateOfBirth(user.getDateOfBirth())
                .address(user.getAddress())
                .employmentType(user.getEmploymentType())
                .role(user.getRole())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
