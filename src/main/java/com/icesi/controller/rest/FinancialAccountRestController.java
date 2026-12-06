package com.icesi.controller.rest;

import com.icesi.security.RequiresBaseCurrency;
import com.icesi.dto.request.FinancialAccountRequest;
import com.icesi.dto.request.FinancialAccountUpdateRequest;
import com.icesi.dto.response.AccountBalanceResponse;
import com.icesi.dto.response.FinancialAccountResponse;
import com.icesi.dto.response.ConsolidatedBalanceResponse;
import com.icesi.mapper.BalanceMapper;
import com.icesi.mapper.FinancialAccountMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.IBalanceService;
import com.icesi.service.IFinancialAccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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

import java.util.List;

@Tag(name = "Cuentas financieras", description = "Cuentas del usuario autenticado y su saldo")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiresBaseCurrency
@RequestMapping("/rest/accounts")
@RequiredArgsConstructor
public class FinancialAccountRestController {

    private final IFinancialAccountService service;
    private final IBalanceService balanceService;
    private final FinancialAccountMapper mapper;
    private final BalanceMapper balanceMapper;

    @Operation(summary = "Listar mis cuentas financieras (filtro opcional por estado)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cuentas del usuario ordenadas por nombre"),
            @ApiResponse(responseCode = "400", description = "El filtro status no es A ni R"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<List<FinancialAccountResponse>> findAll(@AuthenticationPrincipal SecurityUser user,
                                                                  @RequestParam(required = false) Character status) {
        return ResponseEntity.ok(service.findAll(user.getId(), status).stream().map(mapper::entityToDto).toList());
    }

    /** RF11. Ruta literal: Spring la prefiere sobre {@code /{id}}, así que no choca con la consulta por id. */
    @Operation(summary = "Consultar mi saldo consolidado (solo cuentas activas)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Total y detalle del saldo de cada cuenta activa"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping("/balance")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<ConsolidatedBalanceResponse> getConsolidatedBalance(
            @AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(balanceMapper.toResponse(balanceService.getConsolidatedBalance(user.getId())));
    }

    @Operation(summary = "Consultar una cuenta mía")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cuenta encontrada"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario")
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<FinancialAccountResponse> findById(@AuthenticationPrincipal SecurityUser user,
                                                             @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), id)));
    }

    @Operation(summary = "Crear una cuenta financiera")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Cuenta creada", content = @Content(schema = @Schema(implementation = FinancialAccountResponse.class))),
            @ApiResponse(responseCode = "400", description = "Nombre, tipo o saldo inicial inválidos"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "El tipo de cuenta no existe")
    })
    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<FinancialAccountResponse> create(@AuthenticationPrincipal SecurityUser user,
                                                           @Valid @RequestBody FinancialAccountRequest request) {
        FinancialAccountResponse response = mapper.entityToDto(
                service.create(user.getId(), mapper.dtoToEntity(request), request.accountTypeId()));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Actualizar o archivar una cuenta")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cuenta actualizada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "La cuenta o el tipo de cuenta no existen, o la cuenta es de otro usuario")
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<FinancialAccountResponse> update(@AuthenticationPrincipal SecurityUser user,
                                                           @PathVariable Long id,
                                                           @Valid @RequestBody FinancialAccountUpdateRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(
                service.update(user.getId(), id, mapper.dtoToEntity(request), request.accountTypeId())));
    }

    @Operation(summary = "Eliminar una cuenta sin historial")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Cuenta eliminada"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario"),
            @ApiResponse(responseCode = "409", description = "Tiene movimientos, recurrentes o aportes; se archiva con PUT")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        service.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Consultar el saldo de una cuenta")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Saldo inicial, neto de movimientos, aportes activos y saldo actual"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario")
    })
    @GetMapping("/{id}/balance")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<AccountBalanceResponse> getBalance(@AuthenticationPrincipal SecurityUser user,
                                                             @PathVariable Long id) {
        return ResponseEntity.ok(balanceMapper.toResponse(balanceService.getBalance(user.getId(), id)));
    }
}
