package com.icesi.controller.rest;

import com.icesi.dto.request.TransactionRequest;
import com.icesi.dto.response.TransactionResponse;
import com.icesi.mapper.TransactionMapper;
import com.icesi.model.Transaction;
import com.icesi.security.SecurityUser;
import com.icesi.service.ITransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import jakarta.validation.Valid;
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
import java.time.LocalDate;

@RestController
@RequestMapping("/rest/transactions")
@RequiredArgsConstructor
public class TransactionRestController {

    private final ITransactionService transactionService;
    private final TransactionMapper mapper;

    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public Page<TransactionResponse> findAll(@AuthenticationPrincipal SecurityUser user,
                                             @RequestParam(name = "accountId", required = false) Long accountId,
                                             @RequestParam(name = "categoryId", required = false) Long categoryId,
                                             @RequestParam(name = "type", required = false) Character type,
                                             @RequestParam(name = "from", required = false) LocalDate from,
                                             @RequestParam(name = "to", required = false) LocalDate to,
                                             @PageableDefault(size = 20, sort = "date", direction = Sort.Direction.DESC)
                                             Pageable pageable) {
        return transactionService.findAll(user.getId(), accountId, categoryId, type, from, to, pageable)
                .map(mapper::entityToDto);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public TransactionResponse findById(@AuthenticationPrincipal SecurityUser user,
                                        @PathVariable Long id) {
        return mapper.entityToDto(transactionService.findById(user.getId(), id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<TransactionResponse> create(@AuthenticationPrincipal SecurityUser user,
                                                      @Valid @RequestBody TransactionRequest request) {
        Transaction created = transactionService.create(user.getId(), mapper.dtoToEntity(request),
                request.financialAccountId(), request.categoryId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        return ResponseEntity.created(location).body(mapper.entityToDto(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public TransactionResponse update(@AuthenticationPrincipal SecurityUser user,
                                      @PathVariable Long id,
                                      @Valid @RequestBody TransactionRequest request) {
        Transaction updated = transactionService.update(user.getId(), id, mapper.dtoToEntity(request),
                request.financialAccountId(), request.categoryId());
        return mapper.entityToDto(updated);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user,
                                       @PathVariable Long id) {
        transactionService.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
