package com.icesi.controller.rest;

import com.icesi.security.RequiresBaseCurrency;
import com.icesi.dto.response.DebtSummaryResponse;
import com.icesi.dto.response.UpcomingDebtResponse;
import com.icesi.service.result.UpcomingDebt;

import com.icesi.dto.request.DebtRequest;
import com.icesi.dto.response.DebtResponse;
import com.icesi.dto.response.DebtBalanceResponse;
import com.icesi.mapper.DebtMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.IDebtService;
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

@Tag(name = "Deudas", description = "Deudas por pagar y por cobrar de la persona autenticada; resumen y saldo")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiresBaseCurrency
@RequestMapping("/rest/debts")
@RequiredArgsConstructor
public class DebtRestController {
    private final IDebtService service;
    private final DebtMapper mapper;

    @Operation(summary = "Ver el resumen de deudas",
            description = "Totales por pagar y por cobrar y las deudas vencidas o próximas a vencer. El saldo pendiente de cada deuda es el monto original menos los abonos (RF22); las próximas son las de la ventana de 30 días.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Totales por pagar y por cobrar, deudas vencidas y próximas a vencer"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_READ"),
            @ApiResponse(responseCode = "404", description = "La cuenta autenticada dejó de existir")
    })
    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<DebtSummaryResponse> getSummary(
            @Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user) {
        var result = service.getSummary(user.getId());
        return ResponseEntity.ok(new DebtSummaryResponse(result.totalOwed(),
                result.totalReceivable(), result.overdueDebts().stream().map(this::summaryEntry).toList(),
                result.upcomingDebts().stream().map(this::summaryEntry).toList()));
    }

    private UpcomingDebtResponse summaryEntry(UpcomingDebt entry) {
        return new UpcomingDebtResponse(entry.debtId(), entry.counterparty(),
                entry.type(), entry.dueDate(), entry.pendingAmount());
    }

    @Operation(summary = "Listar mis deudas")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Deudas de la persona autenticada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_READ")
    })
    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<List<DebtResponse>> findAll(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(service.findAll(user.getId()).stream().map(mapper::entityToDto).toList());
    }

    @Operation(summary = "Ver una deuda")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Deuda encontrada"),
            @ApiResponse(responseCode = "400", description = "Identificador que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_READ"),
            @ApiResponse(responseCode = "404", description = "Deuda inexistente o de otra persona")
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<DebtResponse> findById(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        return ResponseEntity.ok(mapper.entityToDto(service.findById(user.getId(), id)));
    }

    @Operation(summary = "Registrar una deuda")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Deuda creada", content = @Content(schema = @Schema(implementation = DebtResponse.class))),
            @ApiResponse(responseCode = "400", description = "Contraparte vacía, tipo distinto de D o A, monto no positivo o fechas inválidas (vencimiento anterior al origen)"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_WRITE"),
            @ApiResponse(responseCode = "404", description = "La cuenta autenticada dejó de existir")
    })
    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<DebtResponse> create(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @Valid @RequestBody DebtRequest request) {
        var response = mapper.entityToDto(service.create(user.getId(), mapper.dtoToEntity(request)));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(response.id()).toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "Actualizar una deuda")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Deuda actualizada"),
            @ApiResponse(responseCode = "400", description = "Id que no es un número, datos inválidos, origen posterior a un abono o total menor que lo ya abonado"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_WRITE"),
            @ApiResponse(responseCode = "404", description = "Deuda inexistente o de otra persona")
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<DebtResponse> update(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long id,
                                               @Valid @RequestBody DebtRequest request) {
        return ResponseEntity.ok(mapper.entityToDto(service.update(user.getId(), id, mapper.dtoToEntity(request))));
    }

    @Operation(summary = "Eliminar una deuda")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Deuda eliminada"),
            @ApiResponse(responseCode = "400", description = "Identificador que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_WRITE"),
            @ApiResponse(responseCode = "404", description = "Deuda inexistente o de otra persona"),
            @ApiResponse(responseCode = "409", description = "La deuda tiene abonos")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        service.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Ver el saldo de una deuda",
            description = "El saldo pendiente es el monto original menos los abonos registrados (RF22).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Total, abonado, pendiente y estado de la deuda"),
            @ApiResponse(responseCode = "400", description = "Identificador que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "Sin el permiso FINANCE_READ"),
            @ApiResponse(responseCode = "404", description = "Deuda inexistente o de otra persona")
    })
    @GetMapping("/{id}/balance")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<DebtBalanceResponse> getBalance(@Parameter(hidden = true) @AuthenticationPrincipal SecurityUser user, @PathVariable Long id) {
        var balance = service.getBalance(user.getId(), id);
        return ResponseEntity.ok(new DebtBalanceResponse(balance.debtId(), balance.totalAmount(), balance.paidAmount(),
                balance.pendingAmount(), balance.status().toString()));
    }
}
