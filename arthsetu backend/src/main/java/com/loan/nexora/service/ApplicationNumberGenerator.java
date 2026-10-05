package com.loan.nexora.service;

import com.loan.nexora.entity.ApplicationNumberSequence;
import com.loan.nexora.repository.ApplicationNumberSequenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Generates application numbers in the form ARTH-2026-000001, unique and
 * strictly increasing per calendar year. Runs in its own REQUIRES_NEW
 * transaction so the row lock is held only for the instant it takes to
 * bump the counter, not for the whole application-creation transaction.
 */
@Component
@RequiredArgsConstructor
public class ApplicationNumberGenerator {

    private final ApplicationNumberSequenceRepository sequenceRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String generateNext() {
        int year = LocalDate.now().getYear();

        ApplicationNumberSequence sequence = sequenceRepository.lockByYear(year)
                .orElseGet(() -> sequenceRepository.save(
                        ApplicationNumberSequence.builder().year(year).lastValue(0L).build()));

        sequence.setLastValue(sequence.getLastValue() + 1);
        sequenceRepository.save(sequence);

        return String.format("ARTH-%d-%06d", year, sequence.getLastValue());
    }
}
