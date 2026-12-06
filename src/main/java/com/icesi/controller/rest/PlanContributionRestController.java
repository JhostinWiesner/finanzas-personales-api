package com.icesi.controller.rest;

import com.icesi.security.RequiresBaseCurrency;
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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Aportes de planes", description = "Aportes realizados a los planes de ahorro")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiresBaseCurrency
@RequestMapping("/rest/savings-plans/{planId}/contributions")
@RequiredArgsConstructor
public class PlanContributionRestController {
    private final IPlanContributionService service;
    private final PlanContributionMapper mapper;

    @Operation(summary = "Listar los aportes de un plan",
            description = "Con mine=true devuelve solo los aportes de la persona autenticada; permite ver el historial propio aunque ya se haya retirado. No expone las cuentas financieras ajenas.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Aportes del plan o, con mine=true, solo los propios"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número o parámetro mine inválido"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan inexistente o de otra persona")
    })
    @GetMapping
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<List<PlanContributionResponse>> findAll(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @RequestParam(defaultValue = "false") boolean mine) {
        return ResponseEntity.ok(
            service.findAll(user.getId(), planId, mine).stream().map(mapper::entityToDto).toList());
    }

    @Operation(summary = "Ver un aporte")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Aporte encontrado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan o aporte inexistente o ajeno")
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanContributionResponse> findById(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), planId, id)));
    }

    @Operation(summary = "Registrar un aporte")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Aporte creado", content = @Content(schema = @Schema(implementation = PlanContributionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, monto no positivo, fecha futura, cuenta inactiva o plan inactivo"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan, membresía aceptada o cuenta financiera inexistente o ajena")
    })
    @PostMapping
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanContributionResponse> create(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @Valid @RequestBody PlanContributionRequest request) {
        var response = mapper.entityToDto(
            service.create(user.getId(), planId, mapper.dtoToEntity(request), request.financialAccountId()));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                           .path("/{id}")
                           .buildAndExpand(response.id())
                           .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Actualizar un aporte")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Aporte actualizado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, datos inválidos, aporte retirado o membresía no aceptada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan, aporte o cuenta financiera inexistente o ajeno")
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanContributionResponse> update(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user,
        @PathVariable Long planId, @PathVariable Long id,
        @Valid @RequestBody PlanContributionRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(
            user.getId(), planId, id, mapper.dtoToEntity(request), request.financialAccountId())));
    }

    @Operation(summary = "Retirar un aporte")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Aporte retirado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan o aporte inexistente o ajeno")
    })
    @PatchMapping("/{id}/withdraw")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<PlanContributionResponse> withdraw(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.withdraw(user.getId(), planId, id)));
    }

    @Operation(summary = "Retirar un aporte (DELETE)",
            description = "Equivale a retirar el aporte.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Aporte retirado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso SAVINGS_MANAGE"),
            @ApiResponse(responseCode = "404", description = "Plan o aporte inexistente o ajeno")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('SAVINGS_MANAGE')")
    public ResponseEntity<Void> delete(
        @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long planId, @PathVariable Long id) {
        service.withdraw(user.getId(), planId, id);
        return ResponseEntity.noContent().build();
    }
}
