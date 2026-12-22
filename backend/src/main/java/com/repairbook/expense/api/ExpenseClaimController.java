package com.repairbook.expense.api;

import com.repairbook.common.error.BusinessException;
import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.security.SecurityContextHelper;
import com.repairbook.expense.api.dto.ExpenseActionRequests;
import com.repairbook.expense.api.dto.ExpenseDetailResponse;
import com.repairbook.expense.api.dto.ExpenseSummaryResponse;
import com.repairbook.expense.application.ExpenseClaimService;
import com.repairbook.expense.domain.ExpenseStatus;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/expense-claims")
public class ExpenseClaimController {

    private final ExpenseClaimService expenseClaimService;
    private final ExpenseClaimMapper mapper;

    public ExpenseClaimController(ExpenseClaimService expenseClaimService, ExpenseClaimMapper mapper) {
        this.expenseClaimService = expenseClaimService;
        this.mapper = mapper;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ExpenseDetailResponse create(
            @RequestParam String description,
            @RequestParam long amount,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate spentOn,
            @RequestParam(required = false) Long ticketId,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false, defaultValue = "false") boolean autoApprove,
            @RequestPart(value = "files", required = false) List<MultipartFile> files
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        List<ExpenseClaimService.UploadedImage> images = toUploadedImages(files);
        return mapper.toDetailResponse(expenseClaimService.create(
                employeeId,
                ticketId,
                description,
                amount,
                spentOn,
                autoApprove,
                images,
                currentUser
        ));
    }

    @GetMapping
    public PageResponse<ExpenseSummaryResponse> list(
            @RequestParam(required = false) ExpenseStatus status,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var params = new PageRequestParams(page, size, sort, true);
        var result = expenseClaimService.list(status, employeeId, from, to, params, currentUser);
        return new PageResponse<>(
                result.items().stream().map(mapper::toSummaryResponse).toList(),
                result.page(),
                result.size(),
                result.totalItems(),
                result.totalPages()
        );
    }

    @GetMapping("/{id}")
    public ExpenseDetailResponse getById(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return mapper.toDetailResponse(expenseClaimService.getById(id, currentUser));
    }

    @PostMapping(value = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ExpenseDetailResponse addAttachments(
            @PathVariable Long id,
            @RequestPart("files") List<MultipartFile> files
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return mapper.toDetailResponse(
                expenseClaimService.addAttachments(id, toUploadedImages(files), currentUser)
        );
    }

    @GetMapping("/{id}/attachments/{aid}")
    public ResponseEntity<byte[]> getAttachment(
            @PathVariable Long id,
            @PathVariable Long aid,
            @RequestParam(required = false, defaultValue = "false") boolean thumbnail
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var binary = expenseClaimService.loadAttachment(id, aid, thumbnail, currentUser);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(binary.contentType()))
                .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES).cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + binary.originalName().replace("\"", "") + "\"")
                .body(binary.bytes());
    }

    @PostMapping("/{id}/approve")
    public ExpenseDetailResponse approve(
            @PathVariable Long id,
            @RequestBody(required = false) ExpenseActionRequests.ApproveExpenseRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        Long version = request != null ? request.version() : null;
        return mapper.toDetailResponse(expenseClaimService.approve(id, version, currentUser));
    }

    @PostMapping("/{id}/reject")
    public ExpenseDetailResponse reject(
            @PathVariable Long id,
            @Valid @RequestBody ExpenseActionRequests.RejectExpenseRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return mapper.toDetailResponse(expenseClaimService.reject(id, request.reason(), request.version(), currentUser));
    }

    @PostMapping("/{id}/cancel")
    public ExpenseDetailResponse cancel(
            @PathVariable Long id,
            @RequestBody(required = false) ExpenseActionRequests.CancelExpenseRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        Long version = request != null ? request.version() : null;
        return mapper.toDetailResponse(expenseClaimService.cancel(id, version, currentUser));
    }

    private List<ExpenseClaimService.UploadedImage> toUploadedImages(List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            return List.of();
        }
        List<ExpenseClaimService.UploadedImage> result = new ArrayList<>();
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                continue;
            }
            try {
                result.add(new ExpenseClaimService.UploadedImage(file.getOriginalFilename(), file.getBytes()));
            } catch (IOException ex) {
                throw new BusinessException("FILE_READ_FAILED", "Không thể đọc tệp tải lên.", HttpStatus.BAD_REQUEST);
            }
        }
        return result;
    }
}
