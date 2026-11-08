package com.icesi.controller.rest;

import com.icesi.dto.request.BudgetRequest;
import com.icesi.dto.request.BudgetUpdateRequest;
import com.icesi.dto.response.BudgetResponse;
import com.icesi.mapper.BudgetMapper;
import com.icesi.model.Budget;
import com.icesi.security.SecurityUser;
import com.icesi.service.IBudgetService;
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
@RequestMapping("/rest/budgets")
@RequiredArgsConstructor
public class BudgetRestController {

    private final IBudgetService budgetService;
    private final BudgetMapper mapper;

    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public List<BudgetResponse> findAll(@AuthenticationPrincipal SecurityUser user,
                                        @RequestParam(name = "month", required = false) Integer month,
                                        @RequestParam(name = "year", required = false) Integer year) {
        return budgetService.findAll(user.getId(), month, year).stream()
                .map(mapper::entityToDto)
                .toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public BudgetResponse findById(@AuthenticationPrincipal SecurityUser user,
                                   @PathVariable Long id) {
        return mapper.entityToDto(budgetService.findById(user.getId(), id));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<BudgetResponse> create(@AuthenticationPrincipal SecurityUser user,
                                                 @Valid @RequestBody BudgetRequest request) {
        Budget created = budgetService.create(user.getId(), mapper.dtoToEntity(request), request.categoryId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        return ResponseEntity.created(location).body(mapper.entityToDto(created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public BudgetResponse update(@AuthenticationPrincipal SecurityUser user,
                                 @PathVariable Long id,
                                 @Valid @RequestBody BudgetUpdateRequest request) {
        Budget updated = budgetService.update(user.getId(), id, mapper.dtoToEntity(request));
        return mapper.entityToDto(updated);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user,
                                       @PathVariable Long id) {
        budgetService.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
