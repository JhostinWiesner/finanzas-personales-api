package com.icesi.controller.rest;

import com.icesi.dto.response.DebtSummaryResponse;
import com.icesi.dto.response.UpcomingDebtResponse;
import com.icesi.service.result.UpcomingDebt;

import com.icesi.dto.request.DebtRequest;
import com.icesi.dto.response.DebtResponse;
import com.icesi.dto.response.DebtBalanceResponse;
import com.icesi.mapper.DebtMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.IDebtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.util.List;

@RestController
@RequestMapping("/rest/debts")
@RequiredArgsConstructor
public class DebtRestController {
    private final IDebtService service;
    private final DebtMapper mapper;

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<DebtSummaryResponse> getSummary(
            @AuthenticationPrincipal SecurityUser user) {
        var result = service.getSummary(user.getId());
        return ResponseEntity.ok(new DebtSummaryResponse(result.totalOwed(),
                result.totalReceivable(), result.overdueDebts().stream().map(this::summaryEntry).toList(),
                result.upcomingDebts().stream().map(this::summaryEntry).toList()));
    }

    private UpcomingDebtResponse summaryEntry(UpcomingDebt entry) {
        return new UpcomingDebtResponse(entry.debtId(), entry.counterparty(),
                entry.type(), entry.dueDate(), entry.pendingAmount());
    }

    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<List<DebtResponse>> findAll(@AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(service.findAll(user.getId()).stream().map(mapper::entityToDto).toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<DebtResponse> findById(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<DebtResponse> create(@AuthenticationPrincipal SecurityUser user, @Valid @RequestBody DebtRequest request) {
        var response = mapper.entityToDto(service.create(user.getId(), mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<DebtResponse> update(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id,
                                               @Valid @RequestBody DebtRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(user.getId(), id, mapper.dtoToEntity(request))));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        service.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/balance")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<DebtBalanceResponse> getBalance(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        var balance = service.getBalance(user.getId(), id);
        return ResponseEntity.ok(new DebtBalanceResponse(balance.debtId(), balance.totalAmount(), balance.paidAmount(),
                balance.pendingAmount(), balance.status().toString()));
    }
}
