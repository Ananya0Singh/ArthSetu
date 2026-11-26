package com.loan.nexora.repository;

import com.loan.nexora.entity.LoanApplicationEntity;
import com.loan.nexora.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LoanApplicationRepository extends JpaRepository<LoanApplicationEntity, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<LoanApplicationEntity> {

    /** Row lock for state-changing officer/admin actions (approve, reject, assign, disburse): serialises concurrent decisions. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from LoanApplicationEntity a where a.id = :id")
    Optional<LoanApplicationEntity> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

    long countByStatusNot(com.loan.nexora.entity.ApplicationStatus status);
    long countByStatus(com.loan.nexora.entity.ApplicationStatus status);
    long countByStatusIn(java.util.Collection<com.loan.nexora.entity.ApplicationStatus> statuses);
    long countByAssignedOfficer(com.loan.nexora.entity.LoanOfficer officer);
    long countByAssignedOfficerAndStatus(com.loan.nexora.entity.LoanOfficer officer, com.loan.nexora.entity.ApplicationStatus status);
    long countByAssignedOfficerAndStatusIn(com.loan.nexora.entity.LoanOfficer officer, java.util.Collection<com.loan.nexora.entity.ApplicationStatus> statuses);
    long countByAssignedOfficerIsNullAndStatus(com.loan.nexora.entity.ApplicationStatus status);

    List<LoanApplicationEntity> findByUserOrderByCreatedAtDesc(User user);
    Optional<LoanApplicationEntity> findByIdAndUser(Long id, User user);

    @org.springframework.data.jpa.repository.Query("select a from LoanApplicationEntity a join fetch a.user left join fetch a.loanScheme "
            + "where a.status <> com.loan.nexora.entity.ApplicationStatus.DRAFT order by a.createdAt desc")
    List<LoanApplicationEntity> findAllSubmitted();

    @org.springframework.data.jpa.repository.Query("select a from LoanApplicationEntity a join fetch a.user left join fetch a.loanScheme "
            + "where a.status <> com.loan.nexora.entity.ApplicationStatus.DRAFT "
            + "and (a.assignedOfficer is null or a.assignedOfficer.id = :officerId) order by a.createdAt desc")
    List<LoanApplicationEntity> findVisibleToOfficer(@org.springframework.data.repository.query.Param("officerId") Long officerId);
}
