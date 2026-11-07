package com.icesi.controller.rest;

import com.icesi.dto.request.PlanContributionRequest;
import com.icesi.dto.response.PlanContributionResponse;
import com.icesi.mapper.PlanContributionMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.IPlanContributionService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/rest/savings-plans/{planId}/contributions")
@RequiredArgsConstructor
public class PlanContributionRestController {
    private final IPlanContributionService service;
    private final PlanContributionMapper mapper;

    @GetMapping
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<List<PlanContributionResponse>> findAll(@AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @RequestParam(defaultValue = "false") boolean mine) {
        return ResponseEntity.ok(
            service.findAll(user.getId(), planId, mine).stream().map(mapper::entityToDto).toList());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanContributionResponse> findById(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), planId, id)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanContributionResponse> create(@AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @Valid @RequestBody PlanContributionRequest request) {
        var response = mapper.entityToDto(
            service.create(user.getId(), planId, mapper.dtoToEntity(request), request.financialAccountId()));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                           .path("/{id}")
                           .buildAndExpand(response.id())
                           .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanContributionResponse> update(@AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @PathVariable Long id,
        @Valid @RequestBody PlanContributionRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(
            user.getId(), planId, id, mapper.dtoToEntity(request), request.financialAccountId())));
    }

    @PatchMapping("/{id}/withdraw")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanContributionResponse> withdraw(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.withdraw(user.getId(), planId, id)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<Void> delete(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        service.withdraw(user.getId(), planId, id);
        return ResponseEntity.noContent().build();
    }
}
