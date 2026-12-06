package com.icesi.controller.rest;

import com.icesi.security.RequiresBaseCurrency;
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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Participantes de planes", description = "Invitaciones y participantes de los planes de ahorro compartidos")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiresBaseCurrency
@RequestMapping("/rest/savings-plans")
@RequiredArgsConstructor
public class PlanParticipantRestController {
    private final IPlanParticipantService service;
    private final PlanParticipantMapper mapper;

    @Operation(summary = "Listar mis invitaciones a planes")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Invitaciones recibidas por la persona autenticada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE")
    })
    @GetMapping("/invitations")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<List<PlanInvitationResponse>> findInvitations(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(service.findInvitations(user.getId())
                .stream()
                .map(p
                    -> new PlanInvitationResponse(p.getId(), p.getPlan().getId(), p.getPlan().getName(),
                        p.getPlan().getOwner().getFullName(), p.getStatus()))
                .toList());
    }

    @Operation(summary = "Listar los participantes de un plan")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Participantes del plan"),
            @ApiResponse(responseCode = "400", description = "Identificador que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan inexistente o de otra persona")
    })
    @GetMapping("/{planId}/participants")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<List<PlanParticipantResponse>> findAll(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(
            service.findAll(user.getId(), planId).stream().map(mapper::entityToDto).toList());
    }

    @Operation(summary = "Ver un participante")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Participante encontrado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan o participante inexistente o ajeno")
    })
    @GetMapping("/{planId}/participants/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> findById(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), planId, id)));
    }

    @Operation(summary = "Invitar a un participante", description = "Crea una membresía nueva con 201 y Location. Si la persona había rechazado o se había retirado, reutiliza la misma fila y devuelve 200 sin Location, conservando sus aportes históricos.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Invitación registrada"),
            @ApiResponse(responseCode = "201", description = "Invitación creada", content = @Content(schema = @Schema(implementation = PlanParticipantResponse.class))),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, correo vacío, plan individual o plan inactivo"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE, o no es el propietario del plan"),
            @ApiResponse(responseCode = "404", description = "Plan o destinatario inexistente"),
            @ApiResponse(responseCode = "409", description = "La persona ya está invitada o participa en el plan, no ha elegido su moneda base o tiene una distinta a la del propietario")
    })
    @PostMapping("/{planId}/participants")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> invite(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user,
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

    @Operation(summary = "Actualizar la meta individual de un participante")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Meta individual actualizada"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, meta inválida o plan inactivo"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE, o no es el propietario del plan"),
            @ApiResponse(responseCode = "404", description = "Plan o participante inexistente o ajeno")
    })
    @PutMapping("/{planId}/participants/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> updateGoal(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @PathVariable Long id,
        @Valid @RequestBody ParticipantGoalRequest request) {
        return ResponseEntity.ok(
            mapper.entityToDto(service.updateGoal(user.getId(), planId, id, request.individualGoal())));
    }

    @Operation(summary = "Aceptar mi invitación")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Invitación aceptada"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número o invitación que ya no está pendiente"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Invitación inexistente")
    })
    @PatchMapping("/{planId}/participants/me/accept")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> accept(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.accept(user.getId(), planId)));
    }

    @Operation(summary = "Rechazar mi invitación")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Invitación rechazada"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número o invitación que ya no está pendiente"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Invitación inexistente")
    })
    @PatchMapping("/{planId}/participants/me/reject")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> reject(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.reject(user.getId(), planId)));
    }

    @Operation(summary = "Retirarme de un plan",
            description = "Solo un participante aceptado puede retirarse; el propietario del plan no puede salir. Los aportes realizados se conservan.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Participación retirada"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, soy el propietario o mi membresía no está aceptada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan o participación inexistente")
    })
    @PatchMapping("/{planId}/participants/me/withdraw")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> withdrawSelf(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.withdrawSelf(user.getId(), planId)));
    }

    @Operation(summary = "Retirar a un participante",
            description = "Los aportes del participante retirado se conservan.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Participante retirado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, es el propietario o plan inactivo"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE, o no es el propietario del plan"),
            @ApiResponse(responseCode = "404", description = "Plan o participante inexistente o ajeno")
    })
    @PatchMapping("/{planId}/participants/{id}/withdraw")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanParticipantResponse> withdraw(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.withdraw(user.getId(), planId, id)));
    }

    @Operation(summary = "Retirar a un participante (DELETE)",
            description = "Equivale a retirar al participante; sus aportes se conservan.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Participante retirado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, es el propietario o plan inactivo"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE, o no es el propietario del plan"),
            @ApiResponse(responseCode = "404", description = "Plan o participante inexistente o ajeno")
    })
    @DeleteMapping("/{planId}/participants/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<Void> delete(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        service.withdraw(user.getId(), planId, id);
        return ResponseEntity.noContent().build();
    }
}
