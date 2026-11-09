package com.icesi.controller.rest;

import com.icesi.dto.request.FinancialAccountRequest;
import com.icesi.dto.request.FinancialAccountUpdateRequest;
import com.icesi.dto.response.AccountBalanceResponse;
import com.icesi.dto.response.FinancialAccountResponse;
import com.icesi.dto.response.ConsolidatedBalanceResponse;
import com.icesi.mapper.BalanceMapper;
import com.icesi.mapper.FinancialAccountMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.IBalanceService;
import com.icesi.service.IFinancialAccountService;
import com.icesi.service.result.AccountBalance;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/rest/accounts")
@RequiredArgsConstructor
public class FinancialAccountRestController {

    private final IFinancialAccountService service;
    private final IBalanceService balanceService;
    private final FinancialAccountMapper mapper;
    private final BalanceMapper balanceMapper;

    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<List<FinancialAccountResponse>> findAll(@AuthenticationPrincipal SecurityUser user,
                                                                  @RequestParam(required = false) Character status) {
        return ResponseEntity.ok(service.findAll(user.getId(), status).stream().map(mapper::entityToDto).toList());
    }

    /** RF11. Ruta literal: Spring la prefiere sobre {@code /{id}}, así que no choca con la consulta por id. */
    @GetMapping("/balance")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<ConsolidatedBalanceResponse> getConsolidatedBalance(
            @AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(balanceMapper.toResponse(balanceService.getConsolidatedBalance(user.getId())));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<FinancialAccountResponse> findById(@AuthenticationPrincipal SecurityUser user,
                                                             @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<FinancialAccountResponse> create(@AuthenticationPrincipal SecurityUser user,
                                                           @Valid @RequestBody FinancialAccountRequest request) {
        FinancialAccountResponse response = mapper.entityToDto(
                service.create(user.getId(), mapper.dtoToEntity(request), request.accountTypeId()));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<FinancialAccountResponse> update(@AuthenticationPrincipal SecurityUser user,
                                                           @PathVariable Long id,
                                                           @Valid @RequestBody FinancialAccountUpdateRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(
                service.update(user.getId(), id, mapper.dtoToEntity(request), request.accountTypeId())));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        service.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/balance")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<AccountBalanceResponse> getBalance(@AuthenticationPrincipal SecurityUser user,
                                                             @PathVariable Long id) {
        AccountBalance balance = balanceService.getBalance(user.getId(), id);
        return ResponseEntity.ok(new AccountBalanceResponse(balance.accountId(), balance.initialBalance(),
                balance.transactionsNet(), balance.activeContributions(), balance.currentBalance()));
    }
}
