package com.repairbook.ticket.api;

import com.repairbook.common.paging.PageRequestParams;
import com.repairbook.common.paging.PageResponse;
import com.repairbook.common.security.SecurityContextHelper;
import com.repairbook.ticket.api.dto.AssignTechniciansRequest;
import com.repairbook.ticket.api.dto.CreatePaymentRequest;
import com.repairbook.ticket.api.dto.CreateTicketRequest;
import com.repairbook.ticket.api.dto.ReplaceTicketItemsRequest;
import com.repairbook.ticket.api.dto.TicketDetailResponse;
import com.repairbook.ticket.api.dto.TicketSummaryResponse;
import com.repairbook.ticket.api.dto.TransitionTicketRequest;
import com.repairbook.ticket.api.dto.UpdateTicketRequest;
import com.repairbook.ticket.application.TicketDetailView;
import com.repairbook.ticket.application.TicketService;
import com.repairbook.ticket.domain.TicketStatus;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1")
public class TicketController {

    private final TicketService ticketService;
    private final TicketMapper ticketMapper;

    public TicketController(TicketService ticketService, TicketMapper ticketMapper) {
        this.ticketService = ticketService;
        this.ticketMapper = ticketMapper;
    }

    @GetMapping("/tickets")
    public PageResponse<TicketSummaryResponse> list(
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) Long technicianId,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) Boolean hasDebt,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var params = new PageRequestParams(page, size, sort, true);
        var result = ticketService.list(status, technicianId, customerId, from, to, hasDebt, q, params, currentUser);
        return new PageResponse<>(
                result.items().stream().map(ticketMapper::toSummaryResponse).toList(),
                result.page(),
                result.size(),
                result.totalItems(),
                result.totalPages()
        );
    }

    @GetMapping("/customers/{customerId}/tickets")
    public PageResponse<TicketSummaryResponse> listByCustomer(
            @PathVariable Long customerId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var params = new PageRequestParams(page, size, sort, true);
        var result = ticketService.list(null, null, customerId, null, null, null, null, params, currentUser);
        return new PageResponse<>(
                result.items().stream().map(ticketMapper::toSummaryResponse).toList(),
                result.page(),
                result.size(),
                result.totalItems(),
                result.totalPages()
        );
    }

    @PostMapping("/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketDetailResponse create(@Valid @RequestBody CreateTicketRequest request) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var created = ticketService.create(
                request.customerId(),
                request.deviceType(),
                request.deviceBrand(),
                request.deviceModel(),
                request.problemDescription(),
                request.serviceAddress(),
                request.scheduledAt(),
                request.warrantyUntil(),
                currentUser
        );
        return ticketMapper.toDetailResponse(created);
    }

    @GetMapping("/tickets/{id}")
    public TicketDetailResponse getById(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return ticketMapper.toDetailResponse(ticketService.getDetail(id, currentUser));
    }

    @PatchMapping("/tickets/{id}")
    public TicketDetailResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTicketRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var updated = ticketService.update(
                id,
                request.version(),
                request.deviceType(),
                request.deviceBrand(),
                request.deviceModel(),
                request.problemDescription(),
                request.serviceAddress(),
                request.scheduledAt(),
                request.warrantyUntil(),
                currentUser
        );
        return ticketMapper.toDetailResponse(updated);
    }

    @PostMapping("/tickets/{id}/assignments")
    public TicketDetailResponse assign(
            @PathVariable Long id,
            @Valid @RequestBody AssignTechniciansRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var inputs = request.assignments().stream()
                .map(a -> new TicketDetailView.AssignmentInput(a.employeeId(), a.role(), a.commissionShare()))
                .toList();
        return ticketMapper.toDetailResponse(ticketService.assignTechnicians(id, inputs, currentUser));
    }

    @PostMapping("/tickets/{id}/transitions")
    public TicketDetailResponse transition(
            @PathVariable Long id,
            @Valid @RequestBody TransitionTicketRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return ticketMapper.toDetailResponse(ticketService.transition(id, request.to(), request.note(), currentUser));
    }

    @PutMapping("/tickets/{id}/items")
    public TicketDetailResponse replaceItems(
            @PathVariable Long id,
            @Valid @RequestBody ReplaceTicketItemsRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var items = request.items().stream()
                .map(i -> new TicketDetailView.ItemInput(i.itemType(), i.partId(), i.name(), i.quantity(), i.unitPrice()))
                .toList();
        return ticketMapper.toDetailResponse(
                ticketService.replaceItems(id, items, request.discount(), request.vatRate(), currentUser)
        );
    }

    @PostMapping("/tickets/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketDetailResponse addPayment(
            @PathVariable Long id,
            @Valid @RequestBody CreatePaymentRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var input = new TicketDetailView.PaymentInput(request.amount(), request.method(), request.note());
        return ticketMapper.toDetailResponse(ticketService.addPayment(id, input, currentUser));
    }

    @PostMapping("/tickets/{id}/payments/{pid}/cancel")
    public TicketDetailResponse cancelPayment(
            @PathVariable Long id,
            @PathVariable Long pid,
            @Valid @RequestBody CreatePaymentRequest.CancelPaymentRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return ticketMapper.toDetailResponse(ticketService.cancelPayment(id, pid, request.reason(), currentUser));
    }

    @GetMapping(value = "/tickets/{id}/receipt.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> receiptPdf(@PathVariable Long id) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        byte[] pdfBytes = ticketService.generateReceiptPdf(id, currentUser);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.inline().filename("bien-nhan-" + id + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(pdfBytes);
    }
}
