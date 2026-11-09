package com.icesi.controller.rest;

import com.icesi.dto.request.ParticipantGoalRequest;
import com.icesi.dto.request.PlanParticipantRequest;
import com.icesi.dto.response.PlanInvitationResponse;
import com.icesi.dto.response.PlanParticipantResponse;
import com.icesi.mapper.PlanParticipantMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.IPlanParticipantService;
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
public class PlanParticipantRestController {
    private final IPlanParticipantService service;
    private final PlanParticipantMapper mapper;

    @GetMapping("/invitations")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<List<PlanInvitationResponse>> findInvitations(
        @AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(service.findInvitations(user.getId())
                .stream()
                .map(p
                    -> new PlanInvitationResponse(p.getId(), p.getPlan().getId(), p.getPlan().getName(),
                        p.getPlan().getOwner().getFullName(), p.getStatus()))
                .toList());
    }

    @GetMapping("/{planId}/participants")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<List<PlanParticipantResponse>> findAll(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(
            service.findAll(user.getId(), planId).stream().map(mapper::entityToDto).toList());
    }

    @GetMapping("/{planId}/participants/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> findById(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), planId, id)));
    }

    @PostMapping("/{planId}/participants")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> invite(@AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @Valid @RequestBody PlanParticipantRequest request) {
        var candidate = mapper.dtoToEntity(request);
        var participant = service.invite(user.getId(), planId, candidate, request.inviteeEmail());
        var response = mapper.entityToDto(participant);
        if (candidate.getId() == null)
            return ResponseEntity.ok(response);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                           .path("/{id}")
                           .buildAndExpand(response.id())
                           .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{planId}/participants/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> updateGoal(@AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @PathVariable Long id,
        @Valid @RequestBody ParticipantGoalRequest request) {
        return ResponseEntity.ok(
            mapper.entityToDto(service.updateGoal(user.getId(), planId, id, request.individualGoal())));
    }

    @PatchMapping("/{planId}/participants/me/accept")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> accept(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.accept(user.getId(), planId)));
    }

    @PatchMapping("/{planId}/participants/me/reject")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> reject(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.reject(user.getId(), planId)));
    }

    @PatchMapping("/{planId}/participants/me/withdraw")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> withdrawSelf(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.withdrawSelf(user.getId(), planId)));
    }

    @PatchMapping("/{planId}/participants/{id}/withdraw")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> withdraw(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.withdraw(user.getId(), planId, id)));
    }

    @DeleteMapping("/{planId}/participants/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<Void> delete(
        @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        service.withdraw(user.getId(), planId, id);
        return ResponseEntity.noContent().build();
    }
}
