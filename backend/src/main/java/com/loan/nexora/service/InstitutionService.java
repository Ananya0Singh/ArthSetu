package com.loan.nexora.service;

import com.loan.nexora.dto.NearbyInstitutionResponse;
import com.loan.nexora.entity.Institution;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.repository.InstitutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Nearby participating institutions for the planned map UI. Prototype: reads configured/demo institution rows
 * (latitude/longitude columns) from the database and computes distance with the haversine formula. No paid maps
 * API or key is needed; a real provider can later replace {@link #findNearby}.
 */
@Service
@RequiredArgsConstructor
public class InstitutionService {

    static final double MAX_RADIUS_KM = 500;
    private final InstitutionRepository institutionRepository;

    @Transactional(readOnly = true)
    public List<NearbyInstitutionResponse> findNearby(double lat, double lng, double radiusKm, String category, int limit) {
        if (Double.isNaN(lat) || lat < -90 || lat > 90) throw new BadRequestException("latitude must be between -90 and 90");
        if (Double.isNaN(lng) || lng < -180 || lng > 180) throw new BadRequestException("longitude must be between -180 and 180");
        if (Double.isNaN(radiusKm) || radiusKm <= 0 || radiusKm > MAX_RADIUS_KM) {
            throw new BadRequestException("radiusKm must be greater than 0 and at most " + (int) MAX_RADIUS_KM);
        }
        String cat = category == null || category.isBlank() ? null : category.trim().toUpperCase(Locale.ROOT);
        return institutionRepository.findByActiveTrue().stream()
                .filter(i -> i.getLatitude() != null && i.getLongitude() != null)
                .filter(i -> cat == null || categories(i).contains(cat))
                .map(i -> toResponse(i, distanceKm(lat, lng, i.getLatitude(), i.getLongitude())))
                .filter(r -> r.getDistanceKm() <= radiusKm)
                .sorted(Comparator.comparingDouble(NearbyInstitutionResponse::getDistanceKm))
                .limit(Math.max(1, Math.min(limit, 50)))
                .toList();
    }

    static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0088;
        double dLat = Math.toRadians(lat2 - lat1), dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static List<String> categories(Institution i) {
        if (i.getSupportedCategories() == null || i.getSupportedCategories().isBlank()) return List.of();
        return Arrays.stream(i.getSupportedCategories().split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(s -> s.toUpperCase(Locale.ROOT)).toList();
    }

    private static NearbyInstitutionResponse toResponse(Institution i, double km) {
        return NearbyInstitutionResponse.builder().id(i.getId()).name(i.getName()).institutionType(i.getInstitutionType())
                .address(i.getAddress()).city(i.getCity()).state(i.getState()).latitude(i.getLatitude()).longitude(i.getLongitude())
                .distanceKm(Math.round(km * 10.0) / 10.0).contactPhone(i.getContactPhone()).contactEmail(i.getContactEmail())
                .supportedCategories(categories(i)).build();
    }
}
