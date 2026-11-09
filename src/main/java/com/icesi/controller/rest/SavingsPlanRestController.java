package com.icesi.controller.rest;

import com.icesi.dto.request.SavingsPlanRequest;
import com.icesi.dto.response.*;
import com.icesi.mapper.SavingsPlanMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.ISavingsPlanService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/rest/savings-plans")
@RequiredArgsConstructor
public class SavingsPlanRestController {
    private final ISavingsPlanService service;
    private final SavingsPlanMapper mapper;

    @GetMapping
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<List<SavingsPlanResponse>> findAll(@AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(service.findAll(user.getId()).stream().map(mapper::entityToDto).toList());
    }

    @GetMapping("/{planId}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<SavingsPlanResponse> findById(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), planId)));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<SavingsPlanResponse> create(
        @AuthenticationPrincipal SecurityUser user, @Valid @RequestBody SavingsPlanRequest request) {
        var response = mapper.entityToDto(service.create(user.getId(), mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                           .path("/{id}")
                           .buildAndExpand(response.id())
                           .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{planId}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<SavingsPlanResponse> update(@AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @Valid @RequestBody SavingsPlanRequest request) {
        return ResponseEntity.ok(
            mapper.entityToDto(service.update(user.getId(), planId, mapper.dtoToEntity(request))));
    }

    @DeleteMapping("/{planId}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<Void> delete(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        service.delete(user.getId(), planId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{planId}/progress")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanProgressResponse> getProgress(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        var result = service.getProgress(user.getId(), planId);
        return ResponseEntity.ok(new PlanProgressResponse(result.planId(), result.targetAmount(),
            result.accumulatedAmount(), result.percentage(), result.remainingAmount(), result.monthlyRequired(),
            result.participants()
                .stream()
                .map(p
                    -> new ParticipantProgressResponse(
                        p.participantId(), p.participantName(), p.individualGoal(), p.accumulatedAmount(), p.percentage()))
                .toList()));
    }

    @PatchMapping("/{planId}/close")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<SavingsPlanResponse> close(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.close(user.getId(), planId)));
    }

    @PatchMapping("/{planId}/archive")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<SavingsPlanResponse> archive(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.archive(user.getId(), planId)));
    }
}
