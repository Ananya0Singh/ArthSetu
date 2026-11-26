package com.loan.nexora.service;

import com.loan.nexora.dto.*;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.repository.*;
import com.loan.nexora.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * PROTOTYPE post-approval loan tracking: simulated disbursement, reducing-balance schedule, simulated
 * repayments, dashboard. EMI maths is the existing {@link EmiCalculator}. Nothing here moves real money,
 * calls a payment gateway or changes an application's status.
 */
@Service
@RequiredArgsConstructor
public class LoanAccountService {

    private static final Set<LoanAccountStatus> PAYABLE =
            EnumSet.of(LoanAccountStatus.ACTIVE, LoanAccountStatus.PARTIALLY_PAID, LoanAccountStatus.OVERDUE);

    private final LoanApplicationRepository loanApplicationRepository;
    private final LoanCalculationRepository loanCalculationRepository;
    private final QuestionnaireAnswerRepository questionnaireAnswerRepository;
    private final LoanAccountRepository loanAccountRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final RepaymentRepository repaymentRepository;
    private final LoanAccountEventRepository eventRepository;
    private final ApplicationHistoryService applicationHistoryService;
    private final NotificationService notificationService;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final OfficerAccessService officerAccessService;

    // ================= officer: simulated disbursement =================

    @Transactional
    public LoanAccountResponse disburse(Long applicationId, DisburseRequest request) {
        LoanApplicationEntity app = officerAccessService.forAction(applicationId); // assigned officer (or admin) only
        if (app.getStatus() != ApplicationStatus.APPROVED) {
            throw new BadRequestException("Only APPROVED applications can be disbursed");
        }
        if (loanAccountRepository.findByLoanApplication(app).isPresent()) {
            throw new BadRequestException("A loan account already exists for this application");
        }
        if (app.getLoanScheme() == null) throw new BadRequestException("The application has no selected scheme");
        if (app.getLoanAcceptedAt() == null) {
            throw new BadRequestException("The customer has not accepted the approved loan offer yet; disbursement is not allowed");
        }

        if (app.getApprovedAmount() == null) throw new BadRequestException("The application has no approved amount");
        BigDecimal approved = app.getApprovedAmount().setScale(2, RoundingMode.HALF_UP); // never amountRequested
        BigDecimal disbursed = request != null && request.getDisbursedAmount() != null
                ? request.getDisbursedAmount().setScale(2, RoundingMode.HALF_UP) : approved;
        validateDisbursement(approved, disbursed);
        LocalDate date = request != null && request.getDisbursementDate() != null ? request.getDisbursementDate() : LocalDate.now();
        if (date.isAfter(LocalDate.now())) throw new BadRequestException("Disbursement date cannot be in the future");

        Terms terms = resolveTerms(app);
        BigDecimal rate = terms.rate();
        int tenure = terms.tenure();

        EmiCalculator.Result emi = EmiCalculator.calculate(disbursed, rate, tenure); // existing formula
        LocalDate firstDue = date.plusMonths(1);
        List<AmortizationScheduleGenerator.Row> rows =
                AmortizationScheduleGenerator.generate(disbursed, rate, tenure, emi.monthlyEmi(), firstDue);
        BigDecimal totalRepayment = rows.stream().map(AmortizationScheduleGenerator.Row::emi).reduce(BigDecimal.ZERO, BigDecimal::add);

        User officer = authenticatedUserProvider.getCurrentUser();
        LoanAccount account = loanAccountRepository.save(LoanAccount.builder()
                .loanApplication(app).user(app.getUser()).loanScheme(app.getLoanScheme())
                .approvedAmount(approved).disbursedAmount(disbursed).interestRate(rate).tenureMonths(tenure)
                .emiAmount(emi.monthlyEmi()).totalRepayment(totalRepayment).totalInterest(totalRepayment.subtract(disbursed))
                .outstandingPrincipal(disbursed).totalAmountRepaid(BigDecimal.ZERO.setScale(2))
                .remainingAmount(totalRepayment).disbursementDate(date).emiStartDate(firstDue).nextEmiDate(firstDue)
                .maturityDate(rows.get(rows.size() - 1).dueDate())
                .loanStatus(LoanAccountStatus.DISBURSED).build());

        List<LoanInstallment> installments = rows.stream().map(r -> LoanInstallment.builder().loanAccount(account)
                .installmentNumber(r.number()).dueDate(r.dueDate()).emiAmount(r.emi()).principalComponent(r.principal())
                .interestComponent(r.interest()).remainingPrincipal(r.remainingPrincipal()).build()).toList();
        installmentRepository.saveAll(installments);

        account.setLoanStatus(LoanAccountStatus.ACTIVE); // DISBURSED -> ACTIVE once the schedule exists
        loanAccountRepository.save(account);

        event(account, "LOAN_ACCOUNT_CREATED", "Prototype loan account created", officer);
        event(account, "DISBURSED", "Simulated disbursement of " + money(disbursed) + " on " + date, officer);
        applicationHistoryService.record(app, "LOAN_DISBURSED", app.getStatus(), app.getStatus(),
                "Simulated disbursement of " + money(disbursed), officer);
        notificationService.notify(app.getUser(), NotificationType.LOAN_DISBURSED, "Loan disbursed",
                "Your loan of " + money(disbursed) + " has been disbursed. Your first EMI of " + money(emi.monthlyEmi())
                        + " is due on " + firstDue + ".");
        return toResponse(account, installments);
    }

    record Terms(BigDecimal rate, int tenure) {}

    /** Rate/tenure: the customer's saved calculator result (server-side scheme rate); else scheme rate + questionnaire tenure. */
    private Terms resolveTerms(LoanApplicationEntity app) {
        Optional<LoanCalculation> calc = loanCalculationRepository.findFirstByApplicationOrderByIdDesc(app);
        if (calc.isPresent()) return new Terms(calc.get().getAnnualInterestRate(), calc.get().getTenureMonths());
        if (app.getLoanScheme().getInterestRate() == null) throw new BadRequestException("Interest rate is not configured for this scheme");
        BigDecimal rate = BigDecimal.valueOf(app.getLoanScheme().getInterestRate());
        int tenure = questionnaireAnswerRepository.findByApplication(app).stream()
                .filter(a -> "preferredTenureMonths".equals(a.getQuestionDefinition().getQuestionKey()))
                .map(QuestionnaireAnswer::getAnswerValue).filter(Objects::nonNull).findFirst()
                .map(v -> Integer.parseInt(v.trim()))
                .orElseThrow(() -> new BadRequestException("Repayment tenure is not available for this application"));
        return new Terms(rate, tenure);
    }

    // ================= customer: prototype loan offer + acceptance =================

    @Transactional(readOnly = true)
    public LoanOfferResponse getOffer(Long applicationId) {
        return toOffer(findOwnedApproved(applicationId));
    }

    /** Records the customer's prototype acceptance of the approved terms. Not a legally valid e-signature. */
    @Transactional
    public LoanOfferResponse acceptOffer(Long applicationId) {
        LoanApplicationEntity app = findOwnedApproved(applicationId);
        if (app.getLoanAcceptedAt() != null) throw new BadRequestException("This loan offer has already been accepted");
        if (loanAccountRepository.findByLoanApplication(app).isPresent()) throw new BadRequestException("A loan account already exists for this application");
        app.setLoanAcceptedAt(java.time.LocalDateTime.now());
        loanApplicationRepository.save(app);
        applicationHistoryService.record(app, "LOAN_OFFER_ACCEPTED", app.getStatus(), app.getStatus(),
                "Customer accepted the approved loan offer (prototype acceptance, not a legal e-signature)", app.getUser());
        notificationService.notify(app.getUser(), NotificationType.APPLICATION_UPDATE, "Loan offer accepted",
                "You accepted the approved loan offer for " + app.getApplicationNumber() + ". It will be disbursed by the officer (simulated).");
        return toOffer(app);
    }

    private LoanApplicationEntity findOwnedApproved(Long applicationId) {
        LoanApplicationEntity app = loanApplicationRepository.findByIdAndUser(applicationId, authenticatedUserProvider.getCurrentUser())
                .orElseThrow(() -> new ResourceNotFoundException("Loan application not found: " + applicationId));
        if (app.getStatus() != ApplicationStatus.APPROVED || app.getApprovedAmount() == null || app.getLoanScheme() == null) {
            throw new BadRequestException("There is no approved loan offer for this application");
        }
        return app;
    }

    private LoanOfferResponse toOffer(LoanApplicationEntity app) {
        Terms t = resolveTerms(app);
        EmiCalculator.Result emi = EmiCalculator.calculate(app.getApprovedAmount(), t.rate(), t.tenure());
        return LoanOfferResponse.builder().applicationId(app.getId()).applicationNumber(app.getApplicationNumber())
                .schemeName(app.getLoanScheme().getSchemeName()).amountRequested(app.getAmountRequested())
                .approvedAmount(app.getApprovedAmount()).interestRate(t.rate()).tenureMonths(t.tenure())
                .estimatedEmi(emi.monthlyEmi()).totalInterest(emi.totalInterest()).totalRepayment(emi.totalRepayment())
                .accepted(app.getLoanAcceptedAt() != null).acceptedAt(app.getLoanAcceptedAt()).build();
    }

    static void validateDisbursement(BigDecimal approved, BigDecimal disbursed) {
        if (approved == null || approved.signum() <= 0) throw new BadRequestException("Approved amount must be greater than zero");
        if (disbursed == null || disbursed.signum() <= 0) throw new BadRequestException("Disbursed amount must be greater than zero");
        if (disbursed.compareTo(approved) > 0) throw new BadRequestException("Disbursed amount cannot exceed the approved amount");
    }

    // ================= customer =================

    @Transactional(readOnly = true)
    public DashboardResponse dashboard() {
        User me = authenticatedUserProvider.getCurrentUser();
        List<LoanAccount> accounts = loanAccountRepository.findByUserOrderByCreatedAtDesc(me);
        BigDecimal approved = BigDecimal.ZERO, outstanding = BigDecimal.ZERO, repaid = BigDecimal.ZERO;
        int active = 0;
        DashboardResponse.NextEmi next = null;
        List<LoanAccountResponse> loans = new ArrayList<>();
        for (LoanAccount a : accounts) {
            List<LoanInstallment> inst = installmentRepository.findByLoanAccountOrderByInstallmentNumberAsc(a);
            LoanAccountResponse r = toResponse(a, inst);
            loans.add(r);
            approved = approved.add(a.getApprovedAmount());
            repaid = repaid.add(a.getTotalAmountRepaid());
            if (PAYABLE.contains(a.getLoanStatus())) {
                active++;
                outstanding = outstanding.add(a.getOutstandingPrincipal());
                if (a.getNextEmiDate() != null && (next == null || a.getNextEmiDate().isBefore(next.getDueDate()))) {
                    next = DashboardResponse.NextEmi.builder().loanAccountId(a.getId())
                            .amount(r.getNextEmiAmount()).dueDate(a.getNextEmiDate()).build();
                }
            }
        }
        return DashboardResponse.builder().activeLoans(active).totalApprovedAmount(approved)
                .totalOutstanding(outstanding).totalRepaid(repaid).nextEmi(next)
                .unreadNotifications(notificationService.unreadCount()).recentNotifications(notificationService.recent(5)).loans(loans).build();
    }

    @Transactional(readOnly = true)
    public List<LoanAccountResponse> myLoans() {
        return loanAccountRepository.findByUserOrderByCreatedAtDesc(authenticatedUserProvider.getCurrentUser()).stream()
                .map(a -> toResponse(a, installmentRepository.findByLoanAccountOrderByInstallmentNumberAsc(a))).toList();
    }

    @Transactional(readOnly = true)
    public LoanAccountResponse getMyLoan(Long loanId) {
        LoanAccount a = findOwned(loanId);
        return toResponse(a, installmentRepository.findByLoanAccountOrderByInstallmentNumberAsc(a));
    }

    @Transactional(readOnly = true)
    public List<InstallmentResponse> getMySchedule(Long loanId) {
        return scheduleOf(findOwned(loanId));
    }

    @Transactional(readOnly = true)
    public List<RepaymentResponse> getMyRepayments(Long loanId) {
        return repaymentsOf(findOwned(loanId));
    }

    /** Records a SIMULATED repayment against the customer's own loan account. */
    @Transactional
    public RepaymentResponse recordRepayment(Long loanId, RecordRepaymentRequest request) {
        LoanAccount account = findOwned(loanId);
        if (account.getLoanStatus() == LoanAccountStatus.COMPLETED || account.getLoanStatus() == LoanAccountStatus.CLOSED) {
            throw new BadRequestException("This loan is already completed; no further repayments can be recorded");
        }
        if (!PAYABLE.contains(account.getLoanStatus())) {
            throw new BadRequestException("This loan is not active yet");
        }
        BigDecimal amount = request.getAmount();
        if (amount == null || amount.signum() <= 0) throw new BadRequestException("Repayment amount must be greater than zero");
        if (amount.stripTrailingZeros().scale() > 2) throw new BadRequestException("Amount can have at most 2 decimal places");
        amount = amount.setScale(2, RoundingMode.HALF_UP);
        LocalDate date = request.getPaymentDate() != null ? request.getPaymentDate() : LocalDate.now();
        if (date.isAfter(LocalDate.now())) throw new BadRequestException("Payment date cannot be in the future");

        List<LoanInstallment> installments = installmentRepository.findByLoanAccountOrderByInstallmentNumberAsc(account);
        RepaymentAllocator.markOverdue(installments, LocalDate.now());
        RepaymentAllocator.Allocation alloc = RepaymentAllocator.allocate(installments, amount, date);
        installmentRepository.saveAll(installments);

        RepaymentAllocator.refresh(account, installments);
        loanAccountRepository.save(account);

        Repayment payment = repaymentRepository.save(Repayment.builder().loanAccount(account)
                .paymentReference("SIM-" + date.toString().replace("-", "") + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .amount(amount).principalComponent(alloc.principal()).interestComponent(alloc.interest())
                .paymentDate(date).dueDate(alloc.firstDueDate()).paymentStatus(alloc.lastStatus())
                .paymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : PaymentMethod.OTHER).build());

        User me = account.getUser();
        event(account, "PAYMENT_RECEIVED", "Simulated repayment " + money(amount) + " (" + payment.getPaymentReference() + ")", me);
        notificationService.notify(me, NotificationType.PAYMENT_RECEIVED, "Repayment recorded",
                "Your repayment of " + money(amount) + " has been recorded.");
        if (repaymentRepository.countByLoanAccount(account) <= 1) {
            applicationHistoryService.record(account.getLoanApplication(), "REPAYMENT_STARTED", account.getLoanApplication().getStatus(),
                    account.getLoanApplication().getStatus(), "First simulated repayment recorded", me);
        }
        if (account.getLoanStatus() == LoanAccountStatus.COMPLETED) {
            applicationHistoryService.record(account.getLoanApplication(), "LOAN_COMPLETED", account.getLoanApplication().getStatus(),
                    account.getLoanApplication().getStatus(), "Loan fully repaid", me);
            event(account, "LOAN_COMPLETED", "Loan fully repaid", me);
            notificationService.notify(me, NotificationType.GENERAL, "Loan completed", "Congratulations! Your loan has been fully repaid.");
        }
        return toRepaymentResponse(payment, true);
    }

    // ================= officer (read-only) =================

    @Transactional(readOnly = true)
    public LoanAccountResponse getForOfficer(Long loanId) {
        LoanAccount a = findAnyForOfficer(loanId);
        return toResponse(a, installmentRepository.findByLoanAccountOrderByInstallmentNumberAsc(a));
    }

    @Transactional(readOnly = true)
    public List<LoanAccountResponse> listForOfficer(LoanAccountStatus status) {
        return loanAccountRepository.findAll().stream()
                .filter(a -> status == null || a.getLoanStatus() == status)
                .filter(a -> canOfficerView(a))
                .map(a -> toResponse(a, installmentRepository.findByLoanAccountOrderByInstallmentNumberAsc(a))).toList();
    }

    @Transactional(readOnly = true)
    public List<InstallmentResponse> scheduleForOfficer(Long loanId) { return scheduleOf(findAnyForOfficer(loanId)); }

    @Transactional(readOnly = true)
    public List<RepaymentResponse> repaymentsForOfficer(Long loanId) { return repaymentsOf(findAnyForOfficer(loanId)); }

    // ================= helpers =================

    private LoanAccount findOwned(Long loanId) {
        return loanAccountRepository.findByIdAndUser(loanId, authenticatedUserProvider.getCurrentUser())
                .orElseThrow(() -> new ResourceNotFoundException("Loan account not found: " + loanId));
    }

    private boolean canOfficerView(LoanAccount a) {
        try { officerAccessService.assertCanView(a.getLoanApplication()); return true; }
        catch (com.loan.nexora.exception.ForbiddenException e) { return false; }
    }

    private LoanAccount findAnyForOfficer(Long loanId) {
        LoanAccount a = findAny(loanId);
        officerAccessService.assertCanView(a.getLoanApplication());
        return a;
    }

    private LoanAccount findAny(Long loanId) {
        return loanAccountRepository.findById(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan account not found: " + loanId));
    }

    private List<InstallmentResponse> scheduleOf(LoanAccount a) {
        return installmentRepository.findByLoanAccountOrderByInstallmentNumberAsc(a).stream()
                .map(i -> InstallmentResponse.builder().installmentNumber(i.getInstallmentNumber()).dueDate(i.getDueDate())
                        .emiAmount(i.getEmiAmount()).principalComponent(i.getPrincipalComponent())
                        .interestComponent(i.getInterestComponent()).remainingPrincipal(i.getRemainingPrincipal())
                        .amountPaid(i.getPaidPrincipal().add(i.getPaidInterest())).status(i.getStatus()).build()).toList();
    }

    private List<RepaymentResponse> repaymentsOf(LoanAccount a) {
        List<Repayment> list = repaymentRepository.findByLoanAccountOrderByPaymentDateDescIdDesc(a);
        List<RepaymentResponse> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) out.add(toRepaymentResponse(list.get(i), i == 0));
        return out;
    }

    private RepaymentResponse toRepaymentResponse(Repayment p, boolean latest) {
        return RepaymentResponse.builder().id(p.getId()).paymentReference(p.getPaymentReference())
                .paymentDate(p.getPaymentDate()).amount(p.getAmount()).principalComponent(p.getPrincipalComponent())
                .interestComponent(p.getInterestComponent()).paymentMethod(p.getPaymentMethod())
                .paymentStatus(p.getPaymentStatus()).recordedAt(p.getCreatedAt()).latest(latest).build();
    }

    LoanAccountResponse toResponse(LoanAccount a, List<LoanInstallment> installments) {
        long remainingEmis = installments.stream().filter(i -> RepaymentAllocator.due(i).signum() > 0).count();
        BigDecimal nextAmount = installments.stream().filter(i -> RepaymentAllocator.due(i).signum() > 0)
                .findFirst().map(RepaymentAllocator::due).orElse(null);
        return LoanAccountResponse.builder().id(a.getId()).applicationId(a.getLoanApplication().getId())
                .applicationNumber(a.getLoanApplication().getApplicationNumber())
                .schemeName(a.getLoanScheme().getSchemeName()).loanStatus(a.getLoanStatus())
                .approvedAmount(a.getApprovedAmount()).disbursedAmount(a.getDisbursedAmount())
                .interestRate(a.getInterestRate()).tenureMonths(a.getTenureMonths()).emiAmount(a.getEmiAmount())
                .totalInterest(a.getTotalInterest()).totalRepayment(a.getTotalRepayment())
                .outstandingPrincipal(a.getOutstandingPrincipal()).totalAmountRepaid(a.getTotalAmountRepaid())
                .remainingAmount(a.getRemainingAmount()).emisRemaining((int) remainingEmis)
                .disbursementDate(a.getDisbursementDate()).loanStartDate(a.getEmiStartDate())
                .nextEmiDate(a.getNextEmiDate()).nextEmiAmount(nextAmount).maturityDate(a.getMaturityDate())
                .totalInstallments(installments.size()).paidInstallments(installments.size() - (int) remainingEmis)
                .applicationStatus(a.getLoanApplication().getStatus()).build();
    }

    private void event(LoanAccount account, String type, String description, User by) {
        eventRepository.save(LoanAccountEvent.builder().loanAccount(account).eventType(type)
                .description(description).performedBy(by).build());
    }

    static String money(BigDecimal v) { return "₹" + v.setScale(2, RoundingMode.HALF_UP).toPlainString(); }
}
