package com.repairbook.ticket.application;

import com.repairbook.audit.application.AuditService;
import com.repairbook.common.error.BusinessException;
import com.repairbook.common.money.Money;
import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.paging.SortWhitelist;
import com.repairbook.common.security.CurrentUser;
import com.repairbook.customer.application.CustomerService;
import com.repairbook.customer.domain.Customer;
import com.repairbook.employee.application.EmployeeService;
import com.repairbook.ticket.domain.AssignmentRole;
import com.repairbook.ticket.domain.Ticket;
import com.repairbook.ticket.domain.TicketAssignment;
import com.repairbook.ticket.domain.TicketItem;
import com.repairbook.ticket.domain.TicketItemType;
import com.repairbook.ticket.domain.TicketPayment;
import com.repairbook.ticket.domain.TicketStatus;
import com.repairbook.ticket.domain.TicketStatusHistory;
import com.repairbook.ticket.infrastructure.TicketAssignmentRepository;
import com.repairbook.ticket.infrastructure.TicketItemRepository;
import com.repairbook.ticket.infrastructure.TicketPaymentRepository;
import com.repairbook.ticket.infrastructure.TicketReceiptPdfGenerator;
import com.repairbook.ticket.infrastructure.TicketRepository;
import com.repairbook.ticket.infrastructure.TicketStatusHistoryRepository;
import com.repairbook.ticket.infrastructure.TicketSummaryProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class TicketService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final SortWhitelist SORT_WHITELIST = SortWhitelist.ofMap(
            Map.of(
                    "createdAt", "created_at",
                    "scheduledAt", "scheduled_at",
                    "totalAmount", "total_amount",
                    "code", "code"
            ),
            Sort.by(Sort.Direction.DESC, "created_at")
    );

    private final TicketRepository ticketRepository;
    private final TicketAssignmentRepository assignmentRepository;
    private final TicketItemRepository itemRepository;
    private final TicketPaymentRepository paymentRepository;
    private final TicketStatusHistoryRepository historyRepository;
    private final TicketReceiptPdfGenerator pdfGenerator;
    private final CustomerService customerService;
    private final EmployeeService employeeService;
    private final AuditService auditService;

    public TicketService(
            TicketRepository ticketRepository,
            TicketAssignmentRepository assignmentRepository,
            TicketItemRepository itemRepository,
            TicketPaymentRepository paymentRepository,
            TicketStatusHistoryRepository historyRepository,
            TicketReceiptPdfGenerator pdfGenerator,
            CustomerService customerService,
            EmployeeService employeeService,
            AuditService auditService
    ) {
        this.ticketRepository = ticketRepository;
        this.assignmentRepository = assignmentRepository;
        this.itemRepository = itemRepository;
        this.paymentRepository = paymentRepository;
        this.historyRepository = historyRepository;
        this.pdfGenerator = pdfGenerator;
        this.customerService = customerService;
        this.employeeService = employeeService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public boolean existsById(Long id) {
        return id != null && ticketRepository.existsById(id);
    }

    @Transactional(readOnly = true)
    public PageResponse<TicketSummaryView> list(
            TicketStatus status,
            Long technicianId,
            Long customerId,
            LocalDate from,
            LocalDate to,
            Boolean hasDebt,
            String q,
            PageRequestParams pageParams,
            CurrentUser currentUser
    ) {
        Long effectiveTechId = technicianId;
        if (!currentUser.isManagerOrOwner()) {
            if (currentUser.employeeId() == null) {
                return new PageResponse<>(List.of(), pageParams.resolvedPage(), pageParams.resolvedSize(), 0L, 0);
            }
            effectiveTechId = currentUser.employeeId();
        }

        Instant fromAt = from != null ? from.atStartOfDay(VN_ZONE).toInstant() : null;
        Instant toAt = to != null ? to.plusDays(1).atStartOfDay(VN_ZONE).toInstant() : null;
        Pageable pageable = pageParams.toPageable(SORT_WHITELIST);
        String trimmedQ = q == null ? null : q.trim();

        Page<TicketSummaryView> page = ticketRepository.searchSummaries(
                status == null ? null : status.name(),
                effectiveTechId,
                customerId,
                fromAt,
                toAt,
                hasDebt,
                trimmedQ,
                pageable
        ).map(this::toSummaryView);

        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public TicketDetailView getDetail(Long id, CurrentUser currentUser) {
        Ticket ticket = findTicketOrThrow(id);
        ensureCanAccessTicket(ticket.getId(), currentUser);
        return buildDetailView(ticket, currentUser);
    }

    @Transactional
    public TicketDetailView create(
            Long customerId,
            String deviceType,
            String deviceBrand,
            String deviceModel,
            String problemDescription,
            String serviceAddress,
            Instant scheduledAt,
            LocalDate warrantyUntil,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        Customer customer = customerService.getBasicEntity(customerId);
        String resolvedAddress = trimToNull(serviceAddress) != null ? serviceAddress.trim() : customer.getAddress();

        long seq = ticketRepository.nextCodeSequence();
        int year = LocalDate.now(VN_ZONE).getYear();
        String code = String.format("PSC-%d-%06d", year, seq);

        Ticket saved = ticketRepository.save(new Ticket(
                code,
                customer.getId(),
                deviceType.trim(),
                trimToNull(deviceBrand),
                trimToNull(deviceModel),
                problemDescription.trim(),
                resolvedAddress,
                scheduledAt,
                warrantyUntil,
                currentUser.userId()
        ));

        historyRepository.save(new TicketStatusHistory(
                saved.getId(), null, TicketStatus.NEW, currentUser.userId(), "Tạo phiếu mới"
        ));

        return buildDetailView(saved, currentUser);
    }

    @Transactional
    public TicketDetailView update(
            Long id,
            Long expectedVersion,
            String deviceType,
            String deviceBrand,
            String deviceModel,
            String problemDescription,
            String serviceAddress,
            Instant scheduledAt,
            LocalDate warrantyUntil,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        Ticket ticket = findTicketOrThrow(id);
        if (expectedVersion != null && ticket.getVersion() != expectedVersion) {
            throw new BusinessException(
                    "OPTIMISTIC_LOCK_CONFLICT",
                    "Phiếu sửa chữa đã được người khác cập nhật trước đó. Vui lòng tải lại và thử lại.",
                    HttpStatus.CONFLICT
            );
        }
        if (ticket.getStatus() == TicketStatus.CLOSED || ticket.getStatus() == TicketStatus.CANCELLED) {
            throw new BusinessException(
                    "TICKET_NOT_EDITABLE",
                    "Không thể sửa thông tin phiếu đã đóng hoặc đã hủy.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        ticket.updateInfo(
                deviceType != null ? deviceType.trim() : null,
                deviceBrand != null ? trimToNull(deviceBrand) : null,
                deviceModel != null ? trimToNull(deviceModel) : null,
                problemDescription != null ? problemDescription.trim() : null,
                serviceAddress != null ? trimToNull(serviceAddress) : null,
                scheduledAt,
                warrantyUntil,
                currentUser.userId()
        );
        Ticket saved = ticketRepository.saveAndFlush(ticket);
        return buildDetailView(saved, currentUser);
    }

    @Transactional
    public TicketDetailView assignTechnicians(
            Long id,
            List<TicketDetailView.AssignmentInput> inputs,
            CurrentUser currentUser
    ) {
        requireManagerOrOwner(currentUser);
        Ticket ticket = findTicketOrThrow(id);
        if (!ticket.getStatus().isFinancialEditable()) {
            throw new BusinessException(
                    "TICKET_NOT_EDITABLE",
                    "Không thể gán thợ cho phiếu đã đóng hoặc đã hủy.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
        if (inputs == null || inputs.isEmpty()) {
            throw new BusinessException(
                    "ASSIGNMENT_REQUIRED",
                    "Cần chọn ít nhất một thợ chính cho phiếu.",
                    HttpStatus.BAD_REQUEST
            );
        }

        long leadCount = inputs.stream().filter(i -> i.role() == AssignmentRole.LEAD).count();
        if (leadCount != 1) {
            throw new BusinessException(
                    "INVALID_LEAD_ASSIGNMENT",
                    "Mỗi phiếu phải có đúng một thợ chính (LEAD).",
                    HttpStatus.BAD_REQUEST
            );
        }

        Set<Long> seenEmployeeIds = new HashSet<>();
        BigDecimal totalShare = BigDecimal.ZERO;
        for (var input : inputs) {
            if (!seenEmployeeIds.add(input.employeeId())) {
                throw new BusinessException(
                        "DUPLICATE_ASSIGNMENT",
                        "Một nhân viên không thể được gán hai lần vào cùng một phiếu.",
                        HttpStatus.BAD_REQUEST
                );
            }
            if (!employeeService.existsById(input.employeeId())) {
                throw new BusinessException(
                        "EMPLOYEE_NOT_FOUND",
                        "Không tìm thấy nhân viên có mã #" + input.employeeId() + ".",
                        HttpStatus.NOT_FOUND
                );
            }
            BigDecimal share = input.commissionShare() != null ? input.commissionShare() : BigDecimal.ZERO;
            totalShare = totalShare.add(share);
        }
        if (totalShare.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BusinessException(
                    "INVALID_COMMISSION_SHARE",
                    "Tổng tỷ lệ chia hoa hồng không được vượt quá 100%.",
                    HttpStatus.BAD_REQUEST
            );
        }

        assignmentRepository.deleteByTicketId(ticket.getId());
        assignmentRepository.flush();

        List<TicketAssignment> toSave = inputs.stream()
                .map(i -> new TicketAssignment(
                        ticket.getId(),
                        i.employeeId(),
                        i.role(),
                        i.commissionShare() != null ? i.commissionShare() : BigDecimal.ZERO
                ))
                .toList();
        assignmentRepository.saveAll(toSave);

        if (ticket.getStatus() == TicketStatus.NEW) {
            Instant now = Instant.now();
            ticket.applyTransition(TicketStatus.ASSIGNED, now, currentUser.userId());
            ticketRepository.save(ticket);
            historyRepository.save(new TicketStatusHistory(
                    ticket.getId(), TicketStatus.NEW, TicketStatus.ASSIGNED, currentUser.userId(), "Đã gán thợ"
            ));
        }

        return buildDetailView(ticket, currentUser);
    }

    @Transactional
    public TicketDetailView transition(Long id, TicketStatus target, String note, CurrentUser currentUser) {
        Ticket ticket = findTicketOrThrow(id);
        ensureCanAccessTicket(ticket.getId(), currentUser);

        TicketStatus current = ticket.getStatus();
        if (!current.canTransitionTo(target)) {
            throw new BusinessException(
                    "INVALID_STATUS_TRANSITION",
                    "Không thể chuyển phiếu từ trạng thái " + current + " sang " + target + ".",
                    HttpStatus.CONFLICT
            );
        }

        if (!currentUser.isManagerOrOwner()) {
            if (target == TicketStatus.CLOSED || target == TicketStatus.CANCELLED || current.isReopenTo(target)) {
                throw new BusinessException(
                        "ACCESS_DENIED",
                        "Nhân viên không có quyền đóng, hủy hoặc mở lại phiếu sửa chữa.",
                        HttpStatus.FORBIDDEN
                );
            }
        }

        String trimmedNote = trimToNull(note);
        if (current.isReopenTo(target) && trimmedNote == null) {
            throw new BusinessException(
                    "REOPEN_REASON_REQUIRED",
                    "Mở lại phiếu đã đóng bắt buộc phải nhập lý do.",
                    HttpStatus.BAD_REQUEST
            );
        }

        Instant now = Instant.now();
        ticket.applyTransition(target, now, currentUser.userId());
        ticketRepository.save(ticket);
        historyRepository.save(new TicketStatusHistory(
                ticket.getId(), current, target, currentUser.userId(), trimmedNote
        ));

        if (current.isReopenTo(target) || target == TicketStatus.CLOSED || target == TicketStatus.CANCELLED) {
            auditService.record(
                    currentUser.userId(),
                    "TICKET_STATUS_" + target.name(),
                    "TICKET",
                    ticket.getId(),
                    Map.of("status", current.name()),
                    Map.of("status", target.name()),
                    trimmedNote
            );
        }

        return buildDetailView(ticket, currentUser);
    }

    @Transactional
    public TicketDetailView replaceItems(
            Long id,
            List<TicketDetailView.ItemInput> items,
            Long discount,
            BigDecimal vatRate,
            CurrentUser currentUser
    ) {
        Ticket ticket = findTicketOrThrow(id);
        ensureCanAccessTicket(ticket.getId(), currentUser);

        if (!ticket.getStatus().isFinancialEditable()) {
            throw new BusinessException(
                    "TICKET_FINANCIAL_LOCKED",
                    "Phiếu đã đóng hoặc đã hủy nên không thể sửa dòng tiền/vật tư.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        List<TicketDetailView.ItemInput> safeItems = items == null ? List.of() : items;
        long effectiveDiscount = ticket.getDiscount();
        BigDecimal effectiveVatRate = ticket.getVatRate() != null ? ticket.getVatRate() : BigDecimal.ZERO;

        if (!currentUser.isManagerOrOwner()) {
            boolean hasLabor = safeItems.stream().anyMatch(i -> i.itemType() != TicketItemType.PART);
            boolean changedVat = vatRate != null && vatRate.compareTo(effectiveVatRate) != 0;
            if (hasLabor || (discount != null && discount != ticket.getDiscount()) || changedVat) {
                throw new BusinessException(
                        "ACCESS_DENIED",
                        "Thợ chỉ được cập nhật dòng vật tư đã dùng, không được sửa tiền công, giảm giá hoặc VAT.",
                        HttpStatus.FORBIDDEN
                );
            }
            itemRepository.deleteByTicketIdAndItemType(ticket.getId(), TicketItemType.PART);
            itemRepository.flush();
            List<TicketItem> partItems = safeItems.stream()
                    .map(i -> new TicketItem(ticket.getId(), TicketItemType.PART, i.partId(), i.name().trim(), i.quantity(), i.unitPrice()))
                    .toList();
            itemRepository.saveAll(partItems);
        } else {
            if (discount != null) {
                if (discount < 0) {
                    throw new BusinessException("INVALID_DISCOUNT", "Giảm giá không được âm.", HttpStatus.BAD_REQUEST);
                }
                effectiveDiscount = discount;
            }
            if (vatRate != null) {
                if (vatRate.compareTo(BigDecimal.ZERO) < 0 || vatRate.compareTo(BigDecimal.valueOf(100)) > 0) {
                    throw new BusinessException("INVALID_VAT_RATE", "Thuế VAT phải nằm trong khoảng 0% đến 100%.", HttpStatus.BAD_REQUEST);
                }
                effectiveVatRate = vatRate;
            }
            itemRepository.deleteByTicketId(ticket.getId());
            itemRepository.flush();
            List<TicketItem> allItems = safeItems.stream()
                    .map(i -> new TicketItem(ticket.getId(), i.itemType(), i.partId(), i.name().trim(), i.quantity(), i.unitPrice()))
                    .toList();
            itemRepository.saveAll(allItems);
        }

        List<TicketItem> persisted = itemRepository.findByTicketIdOrderByIdAsc(ticket.getId());
        long laborTotal = persisted.stream()
                .filter(i -> i.getItemType() == TicketItemType.LABOR)
                .mapToLong(TicketItem::getAmount)
                .sum();
        long partsTotal = persisted.stream()
                .filter(i -> i.getItemType() == TicketItemType.PART)
                .mapToLong(TicketItem::getAmount)
                .sum();

        long taxable = Math.max(0L, laborTotal + partsTotal - effectiveDiscount);
        long vatAmount = Money.of(taxable)
                .multiply(effectiveVatRate.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP))
                .amount();
        long newTotal = Math.addExact(taxable, vatAmount);
        if (newTotal < ticket.getPaidAmount()) {
            throw new BusinessException(
                    "TOTAL_LESS_THAN_PAID",
                    "Tổng tiền phiếu sau khi sửa (" + newTotal + " đ) không thể nhỏ hơn số tiền đã thu (" + ticket.getPaidAmount() + " đ).",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        ticket.updateTotals(laborTotal, partsTotal, effectiveDiscount, effectiveVatRate, currentUser.userId());
        ticketRepository.save(ticket);
        return buildDetailView(ticket, currentUser);
    }

    @Transactional
    public TicketDetailView addPayment(Long id, TicketDetailView.PaymentInput input, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        Ticket ticket = findTicketOrThrow(id);
        if (!ticket.getStatus().isFinancialEditable()) {
            throw new BusinessException(
                    "TICKET_FINANCIAL_LOCKED",
                    "Không thể thu tiền cho phiếu đã đóng hoặc đã hủy.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
        if (input.amount() <= 0) {
            throw new BusinessException("INVALID_PAYMENT_AMOUNT", "Số tiền thu phải lớn hơn 0 đồng.", HttpStatus.BAD_REQUEST);
        }
        long remaining = ticket.debtAmount();
        if (input.amount() > remaining) {
            throw new BusinessException(
                    "PAYMENT_EXCEEDS_DEBT",
                    "Số tiền thu vượt quá số tiền còn phải thanh toán (" + remaining + " đ).",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        TicketPayment saved = paymentRepository.save(new TicketPayment(
                ticket.getId(),
                input.amount(),
                input.method(),
                currentUser.userId(),
                trimToNull(input.note())
        ));
        ticket.updatePaidAmount(Math.addExact(ticket.getPaidAmount(), saved.getAmount()), currentUser.userId());
        ticketRepository.save(ticket);

        auditService.record(
                currentUser.userId(),
                "TICKET_PAYMENT_ADDED",
                "TICKET",
                ticket.getId(),
                null,
                Map.of("paymentId", saved.getId(), "amount", saved.getAmount(), "method", saved.getMethod().name()),
                saved.getNote()
        );

        return buildDetailView(ticket, currentUser);
    }

    @Transactional
    public TicketDetailView cancelPayment(Long ticketId, Long paymentId, String reason, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        String trimmedReason = trimToNull(reason);
        if (trimmedReason == null) {
            throw new BusinessException("CANCEL_REASON_REQUIRED", "Hủy khoản thu bắt buộc phải nhập lý do.", HttpStatus.BAD_REQUEST);
        }

        Ticket ticket = findTicketOrThrow(ticketId);
        if (!ticket.getStatus().isFinancialEditable()) {
            throw new BusinessException(
                    "TICKET_FINANCIAL_LOCKED",
                    "Không thể hủy khoản thu của phiếu đã đóng hoặc đã hủy.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        TicketPayment payment = paymentRepository.findByIdAndTicketId(paymentId, ticketId)
                .orElseThrow(() -> new BusinessException(
                        "PAYMENT_NOT_FOUND",
                        "Không tìm thấy khoản thu #" + paymentId + ".",
                        HttpStatus.NOT_FOUND
                ));

        if (!payment.isCancelled()) {
            payment.cancel(trimmedReason);
            paymentRepository.save(payment);

            long recalculatedPaid = paymentRepository.findByTicketIdOrderByPaidAtDesc(ticketId).stream()
                    .filter(p -> !p.isCancelled())
                    .mapToLong(TicketPayment::getAmount)
                    .sum();
            ticket.updatePaidAmount(recalculatedPaid, currentUser.userId());
            ticketRepository.save(ticket);

            auditService.record(
                    currentUser.userId(),
                    "TICKET_PAYMENT_CANCELLED",
                    "TICKET",
                    ticketId,
                    Map.of("paymentId", paymentId, "amount", payment.getAmount()),
                    Map.of("cancelled", true, "paidAmount", recalculatedPaid),
                    trimmedReason
            );
        }

        return buildDetailView(ticket, currentUser);
    }

    @Transactional(readOnly = true)
    public byte[] generateReceiptPdf(Long id, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        Ticket ticket = findTicketOrThrow(id);
        Customer customer = customerService.getBasicEntity(ticket.getCustomerId());
        List<TicketAssignment> assignments = assignmentRepository.findByTicketIdOrderByIdAsc(ticket.getId());
        Map<Long, String> employeeNames = employeeService.findNamesByIds(
                assignments.stream().map(TicketAssignment::getEmployeeId).toList()
        );
        List<String> technicianNames = assignments.stream()
                .map(a -> employeeNames.getOrDefault(a.getEmployeeId(), "NV #" + a.getEmployeeId()))
                .toList();
        List<TicketItem> items = itemRepository.findByTicketIdOrderByIdAsc(ticket.getId());
        return pdfGenerator.generate(ticket, customer.getName(), customer.getPhone(), technicianNames, items);
    }

    private TicketDetailView buildDetailView(Ticket ticket, CurrentUser currentUser) {
        Customer customer = customerService.getBasicEntity(ticket.getCustomerId());
        List<TicketAssignment> assignments = assignmentRepository.findByTicketIdOrderByIdAsc(ticket.getId());
        List<Long> employeeIds = assignments.stream().map(TicketAssignment::getEmployeeId).toList();
        Map<Long, String> employeeNames = employeeService.findNamesByIds(employeeIds);

        List<TicketDetailView.AssignmentView> assignmentViews = assignments.stream()
                .map(a -> new TicketDetailView.AssignmentView(
                        a.getId(),
                        a.getEmployeeId(),
                        employeeNames.getOrDefault(a.getEmployeeId(), "NV #" + a.getEmployeeId()),
                        a.getRole(),
                        a.getCommissionShare()
                ))
                .toList();

        List<TicketItem> items = itemRepository.findByTicketIdOrderByIdAsc(ticket.getId());
        List<TicketPayment> payments = paymentRepository.findByTicketIdOrderByPaidAtDesc(ticket.getId());
        List<TicketStatusHistory> history = historyRepository.findByTicketIdOrderByChangedAtAsc(ticket.getId());

        Set<TicketStatus> allowedNext = EnumSet.copyOf(ticket.getStatus().allowedTransitions());
        if (!currentUser.isManagerOrOwner()) {
            allowedNext.remove(TicketStatus.CLOSED);
            allowedNext.remove(TicketStatus.CANCELLED);
            if (ticket.getStatus() == TicketStatus.CLOSED) {
                allowedNext.clear();
            }
        }

        return new TicketDetailView(
                ticket,
                customer.getName(),
                customer.getPhone(),
                assignmentViews,
                items,
                payments,
                history,
                allowedNext
        );
    }

    private TicketSummaryView toSummaryView(TicketSummaryProjection p) {
        long debt = Math.max(0L, p.getTotalAmount() - p.getPaidAmount());
        return new TicketSummaryView(
                p.getId(),
                p.getCode(),
                p.getCustomerId(),
                p.getCustomerName(),
                p.getCustomerPhone(),
                p.getDeviceType(),
                p.getDeviceBrand(),
                p.getDeviceModel(),
                p.getStatus(),
                p.getScheduledAt(),
                p.getCompletedAt(),
                p.getTotalAmount(),
                p.getPaidAmount(),
                debt,
                p.getWarrantyUntil(),
                p.getCreatedAt()
        );
    }

    private Ticket findTicketOrThrow(Long id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "TICKET_NOT_FOUND",
                        "Không tìm thấy phiếu sửa chữa #" + id + ".",
                        HttpStatus.NOT_FOUND
                ));
    }

    private void ensureCanAccessTicket(Long ticketId, CurrentUser currentUser) {
        if (currentUser.isManagerOrOwner()) {
            return;
        }
        if (currentUser.employeeId() == null
                || !assignmentRepository.existsByTicketIdAndEmployeeId(ticketId, currentUser.employeeId())) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Bạn chỉ được xem hoặc thao tác trên phiếu sửa chữa được gán cho mình.",
                    HttpStatus.FORBIDDEN
            );
        }
    }

    private void requireManagerOrOwner(CurrentUser currentUser) {
        if (!currentUser.isManagerOrOwner()) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Chỉ chủ cửa hàng hoặc quản lý mới được thực hiện thao tác này.",
                    HttpStatus.FORBIDDEN
            );
        }
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
