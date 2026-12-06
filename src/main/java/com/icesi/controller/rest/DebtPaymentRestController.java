package com.icesi.controller.rest;

import com.icesi.security.RequiresBaseCurrency;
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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Abonos de deudas", description = "Abonos registrados sobre una deuda de la persona autenticada")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiresBaseCurrency
@RequestMapping("/rest/debts/{debtId}/payments")
@RequiredArgsConstructor
public class DebtPaymentRestController {
    private final IDebtPaymentService service;
    private final DebtPaymentMapper mapper;

    @Operation(summary = "Listar los abonos de una deuda")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Abonos de la deuda"),
            @ApiResponse(responseCode = "400", description = "Identificador que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_READ"),
            @ApiResponse(responseCode = "404", description = "Deuda inexistente o de otra persona")
    })
    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<List<DebtPaymentResponse>> findAll(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long debtId) {
        return ResponseEntity.ok(service.findAll(user.getId(), debtId).stream().map(mapper::entityToDto).toList());
    }

    @Operation(summary = "Ver un abono")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Abono encontrado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_READ"),
            @ApiResponse(responseCode = "404", description = "Deuda o abono inexistente o de otra persona")
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<DebtPaymentResponse> findById(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long debtId,
                                                       @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), debtId, id)));
    }

    @Operation(summary = "Registrar un abono")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Abono creado", content = @Content(schema = @Schema(implementation = DebtPaymentResponse.class))),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, monto no positivo, fecha fuera del rango origen–hoy o abono mayor al saldo pendiente"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_WRITE"),
            @ApiResponse(responseCode = "404", description = "Deuda inexistente o de otra persona")
    })
    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<DebtPaymentResponse> create(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long debtId,
                                                     @Valid @RequestBody DebtPaymentRequest request) {
        var response = mapper.entityToDto(service.create(user.getId(), debtId, mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Actualizar un abono")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Abono actualizado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, monto no positivo, fecha inválida o abono mayor al saldo pendiente"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_WRITE"),
            @ApiResponse(responseCode = "404", description = "Deuda o abono inexistente o de otra persona")
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<DebtPaymentResponse> update(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long debtId,
                                                     @PathVariable Long id, @Valid @RequestBody DebtPaymentRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(user.getId(), debtId, id, mapper.dtoToEntity(request))));
    }

    @Operation(summary = "Eliminar un abono")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Abono eliminado"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_WRITE"),
            @ApiResponse(responseCode = "404", description = "Deuda o abono inexistente o de otra persona")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long debtId, @PathVariable Long id) {
        service.delete(user.getId(), debtId, id);
        return ResponseEntity.noContent().build();
    }
}
