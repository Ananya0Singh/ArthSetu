package com.loan.nexora.service;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.exception.DuplicateResourceException;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.criteria.JoinType;
import java.time.LocalDate;
import java.util.*;

/** ADMIN-only operations: dashboard, paged application search, timeline, officer and institution management. */
@Service
@RequiredArgsConstructor
public class AdminOperationsService {

    static final Set<ApplicationStatus> OPEN =
            EnumSet.of(ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW, ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED);
    static final Set<DocumentVerificationStatus> AWAITING_OFFICER = EnumSet.of(DocumentVerificationStatus.PENDING,
            DocumentVerificationStatus.PROCESSING, DocumentVerificationStatus.PRE_VERIFIED, DocumentVerificationStatus.REVIEW_REQUIRED);

    private final UserRepository userRepository;
    private final LoanApplicationRepository loanApplicationRepository;
    private final LoanSchemeRepository loanSchemeRepository;
    private final LoanOfficerRepository loanOfficerRepository;
    private final InstitutionRepository institutionRepository;
    private final DocumentVerificationRepository documentVerificationRepository;
    private final ApplicationHistoryRepository applicationHistoryRepository;
    private final AdminWorkspaceService adminWorkspaceService;
    private final AdminAuditService auditService;
    private final PasswordEncoder passwordEncoder;

    // ---------------- dashboard (count queries only; zeros on an empty database) ----------------

    @Transactional(readOnly = true)
    public AdminDashboardResponse dashboard() {
        return AdminDashboardResponse.builder()
                .totalApplicants(userRepository.countByRole(Role.CUSTOMER))
                .totalApplications(loanApplicationRepository.countByStatusNot(ApplicationStatus.DRAFT))
                .awaitingReview(loanApplicationRepository.countByStatusIn(
                        List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW)))
                .approved(loanApplicationRepository.countByStatus(ApplicationStatus.APPROVED))
                .rejected(loanApplicationRepository.countByStatus(ApplicationStatus.REJECTED))
                .pendingDocumentVerifications(documentVerificationRepository
                        .countByOfficerDecisionIsNullAndVerificationStatusIn(AWAITING_OFFICER))
                .activeSchemes(loanSchemeRepository.countByActiveTrue())
                .activeOfficers(loanOfficerRepository.countByActiveTrue())
                .activeInstitutions(institutionRepository.countByActiveTrue())
                .recentActivity(adminWorkspaceService.recentActivity().stream().limit(10).toList())
                .build();
    }

    // ---------------- applications: paged + filtered ----------------

    @Transactional(readOnly = true)
    public PageResponse<OfficerApplicationSummaryResponse> searchApplications(ApplicationStatus status, LocalDate from, LocalDate to,
            Long schemeId, Long institutionId, Long officerId, String applicationNumber, int page, int size) {
        if (from != null && to != null && from.isAfter(to)) throw new BadRequestException("'from' date cannot be after 'to' date");
        Specification<LoanApplicationEntity> spec = (root, q, cb) -> cb.notEqual(root.get("status"), ApplicationStatus.DRAFT);
        if (status != null) spec = spec.and((r, q, cb) -> cb.equal(r.get("status"), status));
        if (from != null) spec = spec.and((r, q, cb) -> cb.greaterThanOrEqualTo(r.get("createdAt"), from.atStartOfDay()));
        if (to != null) spec = spec.and((r, q, cb) -> cb.lessThan(r.get("createdAt"), to.plusDays(1).atStartOfDay()));
        if (schemeId != null) spec = spec.and((r, q, cb) -> cb.equal(r.join("loanScheme", JoinType.LEFT).get("id"), schemeId));
        if (officerId != null) spec = spec.and((r, q, cb) -> cb.equal(r.join("assignedOfficer", JoinType.LEFT).get("id"), officerId));
        if (institutionId != null) spec = spec.and((r, q, cb) -> cb.equal(
                r.join("assignedOfficer", JoinType.LEFT).join("institution", JoinType.LEFT).get("id"), institutionId));
        if (applicationNumber != null && !applicationNumber.isBlank()) {
            String n = applicationNumber.trim().toLowerCase(Locale.ROOT);
            spec = spec.and((r, q, cb) -> cb.equal(cb.lower(r.get("applicationNumber")), n));
        }
        var result = loanApplicationRepository.findAll(spec,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "createdAt")));
        return PageResponse.of(result.map(a -> OfficerApplicationSummaryResponse.builder().id(a.getId())
                .applicationNumber(a.getApplicationNumber()).applicantName(a.getUser().getFullName())
                .amountRequested(a.getAmountRequested())
                .schemeName(a.getLoanScheme() != null ? a.getLoanScheme().getSchemeName() : null).status(a.getStatus())
                .assignedOfficerName(a.getAssignedOfficer() != null ? a.getAssignedOfficer().getUser().getFullName() : null)
                .createdAt(a.getCreatedAt()).build()));
    }

    /** Full timeline / audit history of an application (append-only history, including who did what). */
    @Transactional(readOnly = true)
    public List<ApplicationHistoryResponse> timeline(Long applicationId) {
        LoanApplicationEntity a = loanApplicationRepository.findById(applicationId)
                .filter(x -> x.getStatus() != ApplicationStatus.DRAFT)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationId));
        return toHistory(a, applicationHistoryRepository);
    }

    static List<ApplicationHistoryResponse> toHistory(LoanApplicationEntity a, ApplicationHistoryRepository repo) {
        return repo.findByApplicationOrderByCreatedAtAsc(a).stream().map(h -> ApplicationHistoryResponse.builder()
                .id(h.getId()).eventType(h.getEventType()).previousStatus(h.getPreviousStatus()).newStatus(h.getNewStatus())
                .description(h.getDescription())
                .performedByName(h.getPerformedBy() != null ? h.getPerformedBy().getFullName() : null)
                .createdAt(h.getCreatedAt()).build()).toList();
    }

    // ---------------- officers ----------------

    @Transactional(readOnly = true)
    public List<OfficerDetailResponse> officers() {
        return loanOfficerRepository.findAll().stream().map(this::toDetail).toList();
    }

    @Transactional(readOnly = true)
    public OfficerDetailResponse officer(Long id) { return toDetail(findOfficer(id)); }

    @Transactional
    public OfficerDetailResponse createOfficer(CreateOfficerRequest r) {
        String email = r.getEmail().trim().toLowerCase(Locale.ROOT);
        String employeeId = r.getEmployeeId().trim().toUpperCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) throw new DuplicateResourceException("An account with this email already exists");
        if (userRepository.existsByPhone(r.getPhone())) throw new DuplicateResourceException("An account with this phone number already exists");
        if (loanOfficerRepository.existsByEmployeeIdIgnoreCase(employeeId)) throw new DuplicateResourceException("Employee ID already exists");
        Institution institution = institutionRepository.findById(r.getInstitutionId())
                .orElseThrow(() -> new ResourceNotFoundException("Institution not found: " + r.getInstitutionId()));
        if (!institution.isActive()) throw new BadRequestException("The selected institution is not active");

        User user = userRepository.save(User.builder().fullName(r.getFullName().trim()).email(email).phone(r.getPhone())
                .password(passwordEncoder.encode(r.getPassword())).dateOfBirth(r.getDateOfBirth())
                .address(institution.getAddress() != null ? institution.getAddress() : institution.getName())
                .employmentType(EmploymentType.SALARIED).role(Role.OFFICER).build());
        LoanOfficer officer = loanOfficerRepository.save(LoanOfficer.builder().user(user).institution(institution)
                .employeeId(employeeId).designation(r.getDesignation()).active(true).build());
        auditService.log("OFFICER_CREATED", "OFFICER", officer.getId(),
                "Officer " + employeeId + " created for institution " + institution.getId()); // no password / email in audit
        return toDetail(officer);
    }

    @Transactional
    public OfficerDetailResponse setOfficerActive(Long id, boolean active) {
        LoanOfficer o = findOfficer(id);
        if (o.isActive() == active) throw new BadRequestException("Officer is already " + (active ? "active" : "inactive"));
        if (!active && openWorkload(o) > 0) {
            throw new DuplicateResourceException("Officer still has open assigned applications; reassign them before deactivating");
        }
        o.setActive(active);
        loanOfficerRepository.save(o);
        auditService.log(active ? "OFFICER_ACTIVATED" : "OFFICER_DEACTIVATED", "OFFICER", o.getId(), "Officer " + o.getEmployeeId());
        return toDetail(o);
    }

    private LoanOfficer findOfficer(Long id) {
        return loanOfficerRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Officer not found: " + id));
    }

    private long openWorkload(LoanOfficer o) { return loanApplicationRepository.countByAssignedOfficerAndStatusIn(o, OPEN); }

    private OfficerDetailResponse toDetail(LoanOfficer o) {
        return OfficerDetailResponse.builder().id(o.getId()).fullName(o.getUser().getFullName()).email(o.getUser().getEmail())
                .employeeId(o.getEmployeeId()).designation(o.getDesignation()).active(o.isActive())
                .institution(AdminWorkspaceService.toInstitution(o.getInstitution()))
                .openWorkload(openWorkload(o)).totalAssigned(loanApplicationRepository.countByAssignedOfficer(o)).build();
    }

    // ---------------- institutions ----------------

    @Transactional(readOnly = true)
    public InstitutionDetailResponse institution(Long id) { return toDetail(findInstitution(id)); }

    @Transactional
    public InstitutionDetailResponse createInstitution(InstitutionRequest r) {
        Institution i = Institution.builder().build();
        apply(i, r);
        i.setActive(r.getActive() == null || r.getActive());
        Institution saved = institutionRepository.save(i);
        auditService.log("INSTITUTION_CREATED", "INSTITUTION", saved.getId(), "Institution created: " + saved.getName());
        return toDetail(saved);
    }

    @Transactional
    public InstitutionDetailResponse updateInstitution(Long id, InstitutionRequest r) {
        Institution i = findInstitution(id);
        apply(i, r);
        if (r.getActive() != null && r.getActive() != i.isActive()) setInstitutionActiveInternal(i, r.getActive());
        Institution saved = institutionRepository.save(i);
        auditService.log("INSTITUTION_UPDATED", "INSTITUTION", saved.getId(), "Institution updated: " + saved.getName());
        return toDetail(saved);
    }

    @Transactional
    public InstitutionDetailResponse setInstitutionActive(Long id, boolean active) {
        Institution i = findInstitution(id);
        if (i.isActive() == active) throw new BadRequestException("Institution is already " + (active ? "active" : "inactive"));
        setInstitutionActiveInternal(i, active);
        institutionRepository.save(i);
        auditService.log(active ? "INSTITUTION_ACTIVATED" : "INSTITUTION_DEACTIVATED", "INSTITUTION", i.getId(), i.getName());
        return toDetail(i);
    }

    private void setInstitutionActiveInternal(Institution i, boolean active) {
        if (!active && loanOfficerRepository.findByInstitution(i).stream().anyMatch(LoanOfficer::isActive)) {
            throw new DuplicateResourceException("Institution still has active officers; deactivate them first");
        }
        i.setActive(active);
    }

    private Institution findInstitution(Long id) {
        return institutionRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Institution not found: " + id));
    }

    private static void apply(Institution i, InstitutionRequest r) {
        i.setName(r.getName().trim()); i.setInstitutionType(r.getInstitutionType());
        i.setRegistrationNumber(r.getRegistrationNumber()); i.setAddress(r.getAddress()); i.setCity(r.getCity());
        i.setDistrict(r.getDistrict()); i.setState(r.getState()); i.setPincode(r.getPincode());
        i.setContactEmail(r.getContactEmail()); i.setContactPhone(r.getContactPhone());
        i.setLatitude(r.getLatitude()); i.setLongitude(r.getLongitude()); i.setSupportedCategories(r.getSupportedCategories());
    }

    private InstitutionDetailResponse toDetail(Institution i) {
        return InstitutionDetailResponse.builder().id(i.getId()).name(i.getName()).institutionType(i.getInstitutionType())
                .registrationNumber(i.getRegistrationNumber()).address(i.getAddress()).city(i.getCity()).district(i.getDistrict())
                .state(i.getState()).pincode(i.getPincode()).contactEmail(i.getContactEmail()).contactPhone(i.getContactPhone())
                .latitude(i.getLatitude()).longitude(i.getLongitude()).supportedCategories(i.getSupportedCategories())
                .active(i.isActive()).officerCount(loanOfficerRepository.countByInstitution(i)).build();
    }
}
