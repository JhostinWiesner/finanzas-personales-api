package com.icesi.controller.rest;

import com.icesi.dto.request.ConfirmRecurringRequest;
import com.icesi.dto.request.RecurringTransactionRequest;
import com.icesi.dto.request.RecurringTransactionUpdateRequest;
import com.icesi.dto.response.RecurringTransactionResponse;
import com.icesi.dto.response.TransactionResponse;
import com.icesi.mapper.RecurringTransactionMapper;
import com.icesi.mapper.TransactionMapper;
import com.icesi.model.RecurringTransaction;
import com.icesi.model.Transaction;
import com.icesi.security.SecurityUser;
import com.icesi.service.IRecurringTransactionService;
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

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/rest/recurring-transactions")
@RequiredArgsConstructor
public class RecurringTransactionRestController {

    private final IRecurringTransactionService recurringService;
    private final RecurringTransactionMapper recurringMapper;
    private final TransactionMapper transactionMapper;

    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public List<RecurringTransactionResponse> findAll(@AuthenticationPrincipal SecurityUser user,
                                                      @RequestParam(required = false) Character status) {
        return recurringService.findAll(user.getId(), status).stream()
                .map(recurringMapper::entityToDto)
                .toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public RecurringTransactionResponse findById(@AuthenticationPrincipal SecurityUser user,
                                                 @PathVariable Long id) {
        return recurringMapper.entityToDto(recurringService.findById(user.getId(), id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<RecurringTransactionResponse> create(@AuthenticationPrincipal SecurityUser user,
                                                               @Valid @RequestBody RecurringTransactionRequest request) {
        RecurringTransaction created = recurringService.create(user.getId(), recurringMapper.dtoToEntity(request),
                request.financialAccountId(), request.categoryId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        return ResponseEntity.created(location).body(recurringMapper.entityToDto(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public RecurringTransactionResponse update(@AuthenticationPrincipal SecurityUser user,
                                               @PathVariable Long id,
                                               @Valid @RequestBody RecurringTransactionUpdateRequest request) {
        RecurringTransaction updated = recurringService.update(user.getId(), id,
                recurringMapper.dtoToEntity(request), request.financialAccountId(), request.categoryId());
        return recurringMapper.entityToDto(updated);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user,
                                       @PathVariable Long id) {
        recurringService.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<TransactionResponse> confirm(@AuthenticationPrincipal SecurityUser user,
                                                       @PathVariable Long id,
                                                       @Valid @RequestBody ConfirmRecurringRequest request) {
        Transaction confirmed = recurringService.confirm(user.getId(), id,
                transactionMapper.dtoToEntity(request), request.occurrence());
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/rest/transactions/{id}")
                .buildAndExpand(confirmed.getId())
                .toUri();
        return ResponseEntity.created(location).body(transactionMapper.entityToDto(confirmed));
    }
}
