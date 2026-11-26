package com.loan.nexora.controller;

import com.loan.nexora.dto.NearbyInstitutionResponse;
import com.loan.nexora.service.InstitutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Authenticated users: nearby participating institutions (prototype/configured data). */
@RestController
@RequestMapping("/api/institutions")
@RequiredArgsConstructor
public class InstitutionController {

    private final InstitutionService institutionService;

    @GetMapping("/nearby")
    public ResponseEntity<List<NearbyInstitutionResponse>> nearby(
            @RequestParam double latitude, @RequestParam double longitude,
            @RequestParam(defaultValue = "25") double radiusKm,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(institutionService.findNearby(latitude, longitude, radiusKm, category, limit));
    }
}
