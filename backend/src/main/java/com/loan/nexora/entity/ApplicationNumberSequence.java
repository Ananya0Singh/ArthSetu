package com.loan.nexora.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.persistence.Column;

/**
 * Backs sequential, per-year application number generation
 * (ARTH-2026-000001, ARTH-2026-000002, ...). One row per calendar year.
 * Not exposed via any API — internal to ApplicationNumberGenerator.
 */
@Entity
@Table(name = "application_number_sequence")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationNumberSequence {

    @Id
    private Integer year;

    @Column(name = "sequence_value")
    @Builder.Default
    private long lastValue = 0L;
}
