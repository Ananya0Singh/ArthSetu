package com.loan.nexora.repository;

import com.loan.nexora.entity.ApplicationNumberSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ApplicationNumberSequenceRepository extends JpaRepository<ApplicationNumberSequence, Integer> {

    /**
     * Row-locks the counter for this year so concurrent application
     * creations can't be handed the same number.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ApplicationNumberSequence s where s.year = :year")
    Optional<ApplicationNumberSequence> lockByYear(@Param("year") int year);
}
