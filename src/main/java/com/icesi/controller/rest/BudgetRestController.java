package com.icesi.controller.rest;

import com.icesi.dto.request.BudgetRequest;
import com.icesi.dto.request.BudgetUpdateRequest;
import com.icesi.dto.request.ConfirmBudgetSuggestionRequest;
import com.icesi.dto.response.BudgetExecutionResponse;
import com.icesi.dto.response.BudgetResponse;
import com.icesi.dto.response.BudgetSuggestionResponse;
import com.icesi.mapper.BudgetMapper;
import com.icesi.model.Budget;
import com.icesi.security.SecurityUser;
import com.icesi.service.IBudgetService;
import com.icesi.service.result.BudgetExecution;
import com.icesi.service.result.BudgetProposal;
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

    @GetMapping("/{id}/execution")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public BudgetExecutionResponse getExecution(@AuthenticationPrincipal SecurityUser user,
                                                @PathVariable Long id) {
        return toResponse(budgetService.getExecution(user.getId(), id));
    }

    @GetMapping("/execution")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public List<BudgetExecutionResponse> getExecutions(@AuthenticationPrincipal SecurityUser user,
                                                       @RequestParam(name = "month", required = false) Integer month,
                                                       @RequestParam(name = "year", required = false) Integer year) {
        return budgetService.getExecutions(user.getId(), month, year).stream()
                .map(this::toResponse)
                .toList();
    }

    @GetMapping("/suggestions")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public List<BudgetSuggestionResponse> getSuggestions(@AuthenticationPrincipal SecurityUser user,
                                                         @RequestParam(name = "month", required = false) Integer month,
                                                         @RequestParam(name = "year", required = false) Integer year) {
        return budgetService.getSuggestions(user.getId(), month, year).stream()
                .map(suggestion -> new BudgetSuggestionResponse(suggestion.categoryId(),
                        suggestion.categoryName(), suggestion.capAmount()))
                .toList();
    }

    @PostMapping("/suggestions/confirm")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<List<BudgetResponse>> confirmSuggestions(
            @AuthenticationPrincipal SecurityUser user,
            @Valid @RequestBody ConfirmBudgetSuggestionRequest request) {
        List<BudgetProposal> proposals = request.items().stream()
                .map(item -> new BudgetProposal(item.categoryId(), item.capAmount()))
                .toList();
        List<BudgetResponse> created = budgetService
                .confirmSuggestions(user.getId(), request.month(), request.year(), proposals).stream()
                .map(mapper::entityToDto)
                .toList();
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/rest/budgets")
                .queryParam("month", request.month())
                .queryParam("year", request.year())
                .build()
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    private BudgetExecutionResponse toResponse(BudgetExecution execution) {
        return new BudgetExecutionResponse(execution.budgetId(), execution.categoryId(),
                execution.categoryName(), execution.month(), execution.year(), execution.capAmount(),
                execution.consumedAmount(), execution.availableAmount(), execution.percentage(),
                execution.alertLevel().name(), execution.exceededAmount());
    }
}
