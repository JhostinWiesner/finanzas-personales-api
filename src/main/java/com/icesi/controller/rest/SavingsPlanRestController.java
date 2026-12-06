package com.icesi.controller.rest;

import com.icesi.security.RequiresBaseCurrency;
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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Planes de ahorro", description = "Planes de ahorro individuales o compartidos de la persona autenticada")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiresBaseCurrency
@RequestMapping("/rest/savings-plans")
@RequiredArgsConstructor
public class SavingsPlanRestController {
    private final ISavingsPlanService service;
    private final SavingsPlanMapper mapper;

    @Operation(summary = "Listar mis planes de ahorro")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Planes de ahorro de la persona autenticada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE")
    })
    @GetMapping
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<List<SavingsPlanResponse>> findAll(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(service.findAll(user.getId()).stream().map(mapper::entityToDto).toList());
    }

    @Operation(summary = "Ver un plan de ahorro")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Plan encontrado"),
            @ApiResponse(responseCode = "400", description = "Identificador que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan inexistente o de otra persona")
    })
    @GetMapping("/{planId}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<SavingsPlanResponse> findById(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), planId)));
    }

    @Operation(summary = "Crear un plan de ahorro")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Plan creado", content = @Content(schema = @Schema(implementation = SavingsPlanResponse.class))),
            @ApiResponse(responseCode = "400", description = "Meta no positiva, indicador compartido distinto de S o N, o fecha objetivo pasada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "La cuenta autenticada dejó de existir")
    })
    @PostMapping
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<SavingsPlanResponse> create(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @Valid @RequestBody SavingsPlanRequest request) {
        var response = mapper.entityToDto(service.create(user.getId(), mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                           .path("/{id}")
                           .buildAndExpand(response.id())
                           .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Actualizar un plan de ahorro")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Plan actualizado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, datos inválidos, meta menor que el acumulado, cambio de modalidad con aportes o plan inactivo"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE, o no es el propietario del plan"),
            @ApiResponse(responseCode = "404", description = "Plan inexistente o de otra persona")
    })
    @PutMapping("/{planId}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<SavingsPlanResponse> update(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @Valid @RequestBody SavingsPlanRequest request) {
        return ResponseEntity.ok(
            mapper.entityToDto(service.update(user.getId(), planId, mapper.dtoToEntity(request))));
    }

    @Operation(summary = "Eliminar un plan de ahorro")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Plan eliminado"),
            @ApiResponse(responseCode = "400", description = "Identificador que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE, o no es el propietario del plan"),
            @ApiResponse(responseCode = "404", description = "Plan inexistente o de otra persona"),
            @ApiResponse(responseCode = "409", description = "El plan tiene historial de aportes o participantes adicionales")
    })
    @DeleteMapping("/{planId}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<Void> delete(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        service.delete(user.getId(), planId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Ver el progreso de un plan",
            description = "Calcula el ahorro mensual requerido (RF25): meses completos hasta la fecha objetivo, null si el plan está vencido, mínimo 1 mes y redondeo hacia arriba (CEILING). Cada participante incluye su nombre (participantName).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Meta, acumulado, porcentaje, restante, ahorro mensual requerido y avance por participante"),
            @ApiResponse(responseCode = "400", description = "Identificador que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan inexistente o de otra persona")
    })
    @GetMapping("/{planId}/progress")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanProgressResponse> getProgress(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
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

    @Operation(summary = "Cerrar un plan de ahorro")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Plan cerrado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, plan inactivo o meta todavía no alcanzada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE, o no es el propietario del plan"),
            @ApiResponse(responseCode = "404", description = "Plan inexistente o de otra persona")
    })
    @PatchMapping("/{planId}/close")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<SavingsPlanResponse> close(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.close(user.getId(), planId)));
    }

    @Operation(summary = "Archivar un plan de ahorro")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Plan archivado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número o plan ya archivado"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE, o no es el propietario del plan"),
            @ApiResponse(responseCode = "404", description = "Plan inexistente o de otra persona")
    })
    @PatchMapping("/{planId}/archive")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<SavingsPlanResponse> archive(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId) {
        return ResponseEntity.ok(mapper.entityToDto(service.archive(user.getId(), planId)));
    }
}
