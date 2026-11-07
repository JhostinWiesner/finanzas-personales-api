package com.icesi.controller.rest;

import com.icesi.dto.request.DebtPaymentRequest;
import com.icesi.dto.response.DebtPaymentResponse;
import com.icesi.mapper.DebtPaymentMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.IDebtPaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.util.List;

@RestController
@RequestMapping("/rest/debts/{debtId}/payments")
@RequiredArgsConstructor
public class DebtPaymentRestController {
    private final IDebtPaymentService service;
    private final DebtPaymentMapper mapper;

    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<List<DebtPaymentResponse>> findAll(@AuthenticationPrincipal SecurityUser user, @PathVariable Long debtId) {
        return ResponseEntity.ok(service.findAll(user.getId(), debtId).stream().map(mapper::entityToDto).toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<DebtPaymentResponse> findById(@AuthenticationPrincipal SecurityUser user, @PathVariable Long debtId,
                                                       @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), debtId, id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<DebtPaymentResponse> create(@AuthenticationPrincipal SecurityUser user, @PathVariable Long debtId,
                                                     @Valid @RequestBody DebtPaymentRequest request) {
        var response = mapper.entityToDto(service.create(user.getId(), debtId, mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<DebtPaymentResponse> update(@AuthenticationPrincipal SecurityUser user, @PathVariable Long debtId,
                                                     @PathVariable Long id, @Valid @RequestBody DebtPaymentRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(user.getId(), debtId, id, mapper.dtoToEntity(request))));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user, @PathVariable Long debtId, @PathVariable Long id) {
        service.delete(user.getId(), debtId, id);
        return ResponseEntity.noContent().build();
    }
}
