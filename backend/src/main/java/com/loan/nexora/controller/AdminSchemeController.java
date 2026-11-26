package com.loan.nexora.controller;

import com.loan.nexora.dto.AdminSchemeRequest;
import com.loan.nexora.dto.LoanSchemeResponse;
import com.loan.nexora.service.AdminSchemeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** ADMIN only (enforced in SecurityConfig): scheme definitions can never be changed by customers or officers. */
@RestController
@RequestMapping("/api/admin/schemes")
@RequiredArgsConstructor
public class AdminSchemeController {

    private final AdminSchemeService service;

    @GetMapping
    public ResponseEntity<List<LoanSchemeResponse>> list() { return ResponseEntity.ok(service.listAll()); }

    @GetMapping("/{id}")
    public ResponseEntity<LoanSchemeResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(service.get(id));
    }

    @PostMapping
    public ResponseEntity<LoanSchemeResponse> create(@Valid @RequestBody AdminSchemeRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(r));
    }

    @PutMapping("/{id}")
    public ResponseEntity<LoanSchemeResponse> update(@PathVariable Long id, @Valid @RequestBody AdminSchemeRequest r) {
        return ResponseEntity.ok(service.update(id, r));
    }

    @PostMapping("/{id}/activate")
    public ResponseEntity<LoanSchemeResponse> activate(@PathVariable Long id) { return ResponseEntity.ok(service.setActive(id, true)); }

    @PostMapping("/{id}/deactivate")
    public ResponseEntity<LoanSchemeResponse> deactivate(@PathVariable Long id) { return ResponseEntity.ok(service.setActive(id, false)); }
}
