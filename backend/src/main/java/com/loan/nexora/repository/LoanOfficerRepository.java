package com.loan.nexora.repository;

import com.loan.nexora.entity.LoanOfficer;
import com.loan.nexora.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface LoanOfficerRepository extends JpaRepository<LoanOfficer, Long> {
    Optional<LoanOfficer> findByUser(User user);
    boolean existsByEmployeeIdIgnoreCase(String employeeId);
    long countByActiveTrue();
    long countByInstitution(com.loan.nexora.entity.Institution institution);
    java.util.List<LoanOfficer> findByInstitution(com.loan.nexora.entity.Institution institution);
}
