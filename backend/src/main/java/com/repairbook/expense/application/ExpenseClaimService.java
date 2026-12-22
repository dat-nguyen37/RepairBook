package com.repairbook.expense.application;

import com.repairbook.audit.application.AuditService;
import com.repairbook.common.error.BusinessException;
import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.paging.SortWhitelist;
import com.repairbook.common.security.CurrentUser;
import com.repairbook.employee.application.EmployeeService;
import com.repairbook.expense.domain.ExpenseAttachment;
import com.repairbook.expense.domain.ExpenseClaim;
import com.repairbook.expense.domain.ExpenseSource;
import com.repairbook.expense.domain.ExpenseStatus;
import com.repairbook.expense.infrastructure.ExpenseAttachmentRepository;
import com.repairbook.expense.infrastructure.ExpenseClaimRepository;
import com.repairbook.expense.infrastructure.ExpenseSummaryProjection;
import com.repairbook.file.application.FileStorage;
import com.repairbook.ticket.application.TicketService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ExpenseClaimService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final SortWhitelist EXPENSE_SORT = SortWhitelist.ofMap(
            Map.of(
                    "createdAt", "created_at",
                    "spentOn", "spent_on",
                    "amount", "amount",
                    "status", "status"
            ),
            Sort.by(Sort.Order.desc("created_at"), Sort.Order.desc("id"))
    );

    public record UploadedImage(String originalFilename, byte[] bytes) {
    }

    public record AttachmentBinary(byte[] bytes, String contentType, String originalName) {
    }

    private final ExpenseClaimRepository claimRepository;
    private final ExpenseAttachmentRepository attachmentRepository;
    private final EmployeeService employeeService;
    private final TicketService ticketService;
    private final FileStorage fileStorage;
    private final ExpensePayrollPort payrollPort;
    private final AuditService auditService;

    public ExpenseClaimService(
            ExpenseClaimRepository claimRepository,
            ExpenseAttachmentRepository attachmentRepository,
            EmployeeService employeeService,
            TicketService ticketService,
            FileStorage fileStorage,
            ExpensePayrollPort payrollPort,
            AuditService auditService
    ) {
        this.claimRepository = claimRepository;
        this.attachmentRepository = attachmentRepository;
        this.employeeService = employeeService;
        this.ticketService = ticketService;
        this.fileStorage = fileStorage;
        this.payrollPort = payrollPort;
        this.auditService = auditService;
    }

    @Transactional
    public ExpenseDetailView create(
            Long requestedEmployeeId,
            Long ticketId,
            String description,
            long amount,
            LocalDate spentOn,
            boolean autoApprove,
            List<UploadedImage> images,
            CurrentUser currentUser
    ) {
        String trimmedDesc = trimToNull(description);
        if (trimmedDesc == null) {
            throw new BusinessException("DESCRIPTION_REQUIRED", "Vui lòng nhập nội dung chi tiêu.", HttpStatus.BAD_REQUEST);
        }
        if (amount <= 0) {
            throw new BusinessException("INVALID_AMOUNT", "Số tiền hoàn ứng phải lớn hơn 0.", HttpStatus.BAD_REQUEST);
        }
        if (spentOn == null) {
            throw new BusinessException("SPENT_ON_REQUIRED", "Vui lòng chọn ngày chi.", HttpStatus.BAD_REQUEST);
        }

        boolean isManagerCreate = currentUser.isManagerOrOwner() && requestedEmployeeId != null;
        if (!currentUser.isManagerOrOwner() && (requestedEmployeeId != null || autoApprove)) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Chỉ chủ cửa hàng hoặc quản lý mới được tạo hộ hoặc duyệt ngay hoàn ứng.",
                    HttpStatus.FORBIDDEN
            );
        }

        Long targetEmployeeId = isManagerCreate ? requestedEmployeeId : requireOwnEmployeeId(currentUser);
        if (!employeeService.existsById(targetEmployeeId)) {
            throw new BusinessException(
                    "EMPLOYEE_NOT_FOUND",
                    "Không tìm thấy nhân viên #" + targetEmployeeId + ".",
                    HttpStatus.NOT_FOUND
            );
        }
        if (ticketId != null && !ticketService.existsById(ticketId)) {
            throw new BusinessException(
                    "TICKET_NOT_FOUND",
                    "Không tìm thấy phiếu sửa chữa #" + ticketId + ".",
                    HttpStatus.NOT_FOUND
            );
        }

        ExpenseSource source = isManagerCreate ? ExpenseSource.MANAGER : ExpenseSource.SELF;
        List<UploadedImage> safeImages = images == null ? List.of() : images;
        if (source == ExpenseSource.SELF && safeImages.isEmpty()) {
            throw new BusinessException(
                    "ATTACHMENT_REQUIRED",
                    "Vui lòng đính kèm ít nhất một ảnh hóa đơn khi gửi đề nghị hoàn ứng.",
                    HttpStatus.BAD_REQUEST
            );
        }

        // Lưu ảnh trước khi tạo bản ghi DB; nếu có ảnh lỗi magic bytes/dung lượng thì báo lỗi ngay
        List<FileStorage.StoredImage> storedFiles = new ArrayList<>();
        try {
            for (UploadedImage img : safeImages) {
                storedFiles.add(fileStorage.storeImage("expenses", img.originalFilename(), img.bytes()));
            }
        } catch (RuntimeException ex) {
            cleanupStoredFiles(storedFiles);
            throw ex;
        }

        String code = generateCode();
        ExpenseClaim claim = new ExpenseClaim(
                code,
                targetEmployeeId,
                ticketId,
                trimmedDesc,
                amount,
                spentOn,
                source,
                currentUser.userId()
        );

        if (isManagerCreate && autoApprove) {
            Long periodId = payrollPort.resolveOpenPayrollPeriodId(YearMonth.now(VN_ZONE)).orElse(null);
            claim.approve(currentUser.userId(), periodId);
        }

        ExpenseClaim saved = claimRepository.saveAndFlush(claim);

        List<ExpenseAttachment> attachments = new ArrayList<>();
        for (int i = 0; i < storedFiles.size(); i++) {
            FileStorage.StoredImage stored = storedFiles.get(i);
            String origName = safeImages.get(i).originalFilename();
            attachments.add(new ExpenseAttachment(
                    saved.getId(),
                    stored.storageKey(),
                    origName != null && !origName.isBlank() ? origName : "invoice",
                    stored.contentType(),
                    stored.sizeBytes(),
                    stored.thumbnailKey()
            ));
        }
        if (!attachments.isEmpty()) {
            attachmentRepository.saveAll(attachments);
        }

        auditService.record(
                currentUser.userId(),
                saved.getStatus() == ExpenseStatus.APPROVED ? "EXPENSE_CREATED_AND_APPROVED" : "EXPENSE_SUBMITTED",
                "EXPENSE_CLAIM",
                saved.getId(),
                null,
                claimSnapshot(saved),
                isManagerCreate ? "Quản lý tạo hộ hoàn ứng" : null
        );

        return loadDetailOrThrow(saved.getId());
    }

    @Transactional(readOnly = true)
    public PageResponse<ExpenseSummaryView> list(
            ExpenseStatus status,
            Long employeeId,
            LocalDate from,
            LocalDate to,
            PageRequestParams pageParams,
            CurrentUser currentUser
    ) {
        Long effectiveEmployeeId = currentUser.isManagerOrOwner()
                ? employeeId
                : requireOwnEmployeeId(currentUser);
        Pageable pageable = pageParams.toPageable(EXPENSE_SORT);
        Page<ExpenseSummaryView> page = claimRepository.searchSummaries(
                status == null ? null : status.name(),
                effectiveEmployeeId,
                from,
                to,
                pageable
        ).map(this::toSummaryView);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public ExpenseDetailView getById(Long id, CurrentUser currentUser) {
        ExpenseClaim claim = findClaimOrThrow(id);
        requireCanView(claim, currentUser);
        return loadDetailOrThrow(id);
    }

    @Transactional
    public ExpenseDetailView addAttachments(Long id, List<UploadedImage> images, CurrentUser currentUser) {
        if (images == null || images.isEmpty()) {
            throw new BusinessException("ATTACHMENT_REQUIRED", "Vui lòng chọn ít nhất một tệp ảnh.", HttpStatus.BAD_REQUEST);
        }
        ExpenseClaim claim = findClaimOrThrow(id);
        if (!currentUser.isManagerOrOwner()) {
            Long ownEmpId = requireOwnEmployeeId(currentUser);
            if (!ownEmpId.equals(claim.getEmployeeId())) {
                throw new BusinessException("ACCESS_DENIED", "Bạn không có quyền thêm ảnh vào đề nghị của người khác.", HttpStatus.FORBIDDEN);
            }
            if (claim.getStatus() != ExpenseStatus.SUBMITTED) {
                throw new BusinessException("EXPENSE_NOT_EDITABLE", "Chỉ có thể thêm ảnh khi đề nghị đang chờ duyệt.", HttpStatus.CONFLICT);
            }
        }

        List<FileStorage.StoredImage> storedFiles = new ArrayList<>();
        try {
            for (UploadedImage img : images) {
                storedFiles.add(fileStorage.storeImage("expenses", img.originalFilename(), img.bytes()));
            }
        } catch (RuntimeException ex) {
            cleanupStoredFiles(storedFiles);
            throw ex;
        }

        List<ExpenseAttachment> entities = new ArrayList<>();
        for (int i = 0; i < storedFiles.size(); i++) {
            FileStorage.StoredImage stored = storedFiles.get(i);
            String origName = images.get(i).originalFilename();
            entities.add(new ExpenseAttachment(
                    claim.getId(),
                    stored.storageKey(),
                    origName != null && !origName.isBlank() ? origName : "invoice",
                    stored.contentType(),
                    stored.sizeBytes(),
                    stored.thumbnailKey()
            ));
        }
        attachmentRepository.saveAll(entities);
        return loadDetailOrThrow(id);
    }

    @Transactional(readOnly = true)
    public AttachmentBinary loadAttachment(Long claimId, Long attachmentId, boolean thumbnail, CurrentUser currentUser) {
        ExpenseClaim claim = findClaimOrThrow(claimId);
        requireCanView(claim, currentUser);

        ExpenseAttachment attachment = attachmentRepository.findByIdAndClaimId(attachmentId, claimId)
                .orElseThrow(() -> new BusinessException(
                        "ATTACHMENT_NOT_FOUND",
                        "Không tìm thấy ảnh đính kèm #" + attachmentId + ".",
                        HttpStatus.NOT_FOUND
                ));

        boolean useThumb = thumbnail && attachment.getThumbnailKey() != null;
        String key = useThumb ? attachment.getThumbnailKey() : attachment.getStorageKey();
        String contentType = useThumb ? "image/jpeg" : attachment.getContentType();
        byte[] bytes = fileStorage.load(key);
        return new AttachmentBinary(bytes, contentType, attachment.getOriginalName());
    }

    @Transactional
    public ExpenseDetailView approve(Long id, Long expectedVersion, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        ExpenseClaim claim = findClaimOrThrow(id);

        // Idempotent: nếu đã APPROVED thì trả nguyên kết quả, không cộng lặp và không lỗi
        if (claim.getStatus() == ExpenseStatus.APPROVED) {
            return loadDetailOrThrow(id);
        }
        checkVersion(claim, expectedVersion);
        if (claim.getStatus() != ExpenseStatus.SUBMITTED) {
            throw new BusinessException(
                    "EXPENSE_NOT_SUBMITTED",
                    "Chỉ có thể duyệt đề nghị hoàn ứng đang ở trạng thái chờ duyệt.",
                    HttpStatus.CONFLICT
            );
        }

        Long periodId = payrollPort.resolveOpenPayrollPeriodId(YearMonth.now(VN_ZONE)).orElse(null);
        Map<String, Object> before = claimSnapshot(claim);
        boolean changed = claim.approve(currentUser.userId(), periodId);
        if (changed) {
            ExpenseClaim saved = claimRepository.saveAndFlush(claim);
            auditService.record(
                    currentUser.userId(),
                    "EXPENSE_APPROVED",
                    "EXPENSE_CLAIM",
                    saved.getId(),
                    before,
                    claimSnapshot(saved),
                    null
            );
        }
        return loadDetailOrThrow(id);
    }

    @Transactional
    public ExpenseDetailView reject(Long id, String reason, Long expectedVersion, CurrentUser currentUser) {
        requireManagerOrOwner(currentUser);
        String trimmedReason = trimToNull(reason);
        if (trimmedReason == null) {
            throw new BusinessException(
                    "REJECT_REASON_REQUIRED",
                    "Từ chối đề nghị hoàn ứng bắt buộc phải nhập lý do.",
                    HttpStatus.BAD_REQUEST
            );
        }

        ExpenseClaim claim = findClaimOrThrow(id);
        checkVersion(claim, expectedVersion);
        if (claim.getStatus() != ExpenseStatus.SUBMITTED) {
            throw new BusinessException(
                    "EXPENSE_NOT_SUBMITTED",
                    "Chỉ có thể từ chối đề nghị hoàn ứng đang ở trạng thái chờ duyệt.",
                    HttpStatus.CONFLICT
            );
        }

        Map<String, Object> before = claimSnapshot(claim);
        claim.reject(currentUser.userId(), trimmedReason);
        ExpenseClaim saved = claimRepository.saveAndFlush(claim);

        auditService.record(
                currentUser.userId(),
                "EXPENSE_REJECTED",
                "EXPENSE_CLAIM",
                saved.getId(),
                before,
                claimSnapshot(saved),
                trimmedReason
        );
        return loadDetailOrThrow(id);
    }

    @Transactional
    public ExpenseDetailView cancel(Long id, Long expectedVersion, CurrentUser currentUser) {
        ExpenseClaim claim = findClaimOrThrow(id);
        if (!currentUser.isManagerOrOwner()) {
            Long ownEmpId = requireOwnEmployeeId(currentUser);
            if (!ownEmpId.equals(claim.getEmployeeId())) {
                throw new BusinessException(
                        "ACCESS_DENIED",
                        "Bạn chỉ có thể hủy đề nghị hoàn ứng của chính mình.",
                        HttpStatus.FORBIDDEN
                );
            }
        }
        checkVersion(claim, expectedVersion);
        if (claim.getStatus() != ExpenseStatus.SUBMITTED) {
            throw new BusinessException(
                    "EXPENSE_NOT_SUBMITTED",
                    "Chỉ có thể hủy đề nghị hoàn ứng khi đang ở trạng thái chờ duyệt.",
                    HttpStatus.CONFLICT
            );
        }

        Map<String, Object> before = claimSnapshot(claim);
        claim.cancel(currentUser.userId());
        ExpenseClaim saved = claimRepository.saveAndFlush(claim);

        auditService.record(
                currentUser.userId(),
                "EXPENSE_CANCELLED",
                "EXPENSE_CLAIM",
                saved.getId(),
                before,
                claimSnapshot(saved),
                null
        );
        return loadDetailOrThrow(id);
    }

    private String generateCode() {
        int year = LocalDate.now(VN_ZONE).getYear();
        long seq = claimRepository.nextCodeSequence();
        return String.format("HU-%d-%06d", year, seq);
    }

    private ExpenseClaim findClaimOrThrow(Long id) {
        return claimRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "EXPENSE_NOT_FOUND",
                        "Không tìm thấy đề nghị hoàn ứng #" + id + ".",
                        HttpStatus.NOT_FOUND
                ));
    }

    private ExpenseDetailView loadDetailOrThrow(Long id) {
        ExpenseSummaryProjection summary = claimRepository.findSummaryById(id)
                .orElseThrow(() -> new BusinessException(
                        "EXPENSE_NOT_FOUND",
                        "Không tìm thấy đề nghị hoàn ứng #" + id + ".",
                        HttpStatus.NOT_FOUND
                ));
        List<ExpenseDetailView.AttachmentItem> attachments = attachmentRepository.findByClaimIdOrderByIdAsc(id)
                .stream()
                .map(a -> new ExpenseDetailView.AttachmentItem(
                        a.getId(),
                        a.getOriginalName(),
                        a.getContentType(),
                        a.getSizeBytes(),
                        a.getThumbnailKey() != null,
                        a.getCreatedAt()
                ))
                .toList();
        return new ExpenseDetailView(toSummaryView(summary), attachments);
    }

    private void requireCanView(ExpenseClaim claim, CurrentUser currentUser) {
        if (currentUser.isManagerOrOwner()) {
            return;
        }
        Long ownEmpId = requireOwnEmployeeId(currentUser);
        if (!ownEmpId.equals(claim.getEmployeeId())) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Bạn không có quyền xem đề nghị hoàn ứng của người khác.",
                    HttpStatus.FORBIDDEN
            );
        }
    }

    private Long requireOwnEmployeeId(CurrentUser currentUser) {
        if (currentUser.employeeId() == null) {
            throw new BusinessException(
                    "EMPLOYEE_PROFILE_REQUIRED",
                    "Tài khoản của bạn chưa gắn với hồ sơ nhân viên.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }
        return currentUser.employeeId();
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

    private void checkVersion(ExpenseClaim claim, Long expectedVersion) {
        if (expectedVersion != null && claim.getVersion() != expectedVersion) {
            throw new BusinessException(
                    "OPTIMISTIC_LOCK_CONFLICT",
                    "Đề nghị hoàn ứng đã bị thay đổi bởi người khác. Vui lòng tải lại.",
                    HttpStatus.CONFLICT
            );
        }
    }

    private void cleanupStoredFiles(List<FileStorage.StoredImage> storedFiles) {
        for (FileStorage.StoredImage f : storedFiles) {
            fileStorage.delete(f.storageKey());
            fileStorage.delete(f.thumbnailKey());
        }
    }

    private ExpenseSummaryView toSummaryView(ExpenseSummaryProjection p) {
        return new ExpenseSummaryView(
                p.getId(), p.getCode(), p.getEmployeeId(), p.getEmployeeCode(), p.getEmployeeName(),
                p.getTicketId(), p.getTicketCode(), p.getDescription(), p.getAmount(), p.getSpentOn(),
                p.getStatus(), p.getSource(), p.getSubmittedBy(), p.getDecidedBy(), p.getDecidedAt(),
                p.getRejectReason(), p.getPayrollPeriodId(), p.getAttachmentCount(), p.getVersion(),
                p.getCreatedAt(), p.getUpdatedAt()
        );
    }

    private Map<String, Object> claimSnapshot(ExpenseClaim c) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", c.getCode());
        map.put("employeeId", c.getEmployeeId());
        map.put("amount", c.getAmount());
        map.put("spentOn", c.getSpentOn().toString());
        map.put("status", c.getStatus().name());
        map.put("source", c.getSource().name());
        map.put("payrollPeriodId", c.getPayrollPeriodId());
        map.put("rejectReason", c.getRejectReason());
        return map;
    }

    private String trimToNull(String s) {
        if (s == null) return null;
        String trimmed = s.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
