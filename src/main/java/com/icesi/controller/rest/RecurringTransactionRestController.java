package com.icesi.controller.rest;

import com.icesi.security.RequiresBaseCurrency;
import com.icesi.dto.request.ConfirmRecurringRequest;
import com.icesi.dto.request.RecurringTransactionRequest;
import com.icesi.dto.request.RecurringTransactionUpdateRequest;
import com.icesi.dto.response.RecurringTransactionResponse;
import com.icesi.dto.response.TransactionResponse;
import com.icesi.mapper.RecurringTransactionMapper;
import com.icesi.mapper.TransactionMapper;
import com.icesi.model.RecurringTransaction;
import com.icesi.model.Transaction;
import com.icesi.security.SecurityUser;
import com.icesi.service.IRecurringTransactionService;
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

import java.net.URI;
import java.util.List;

@Tag(name = "Movimientos recurrentes", description = "Plantillas de ingresos y gastos que se repiten, y su confirmación como movimiento real")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiresBaseCurrency
@RequestMapping("/rest/recurring-transactions")
@RequiredArgsConstructor
public class RecurringTransactionRestController {

    private final IRecurringTransactionService recurringService;
    private final RecurringTransactionMapper recurringMapper;
    private final TransactionMapper transactionMapper;

    @Operation(summary = "Listar mis movimientos recurrentes (filtro opcional por estado)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recurrentes del usuario ordenados por próxima fecha"),
            @ApiResponse(responseCode = "400", description = "El filtro status no es A, S ni B"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public List<RecurringTransactionResponse> findAll(@AuthenticationPrincipal SecurityUser user,
                                                      @RequestParam(required = false) Character status) {
        return recurringService.findAll(user.getId(), status).stream()
                .map(recurringMapper::entityToDto)
                .toList();
    }

    @Operation(summary = "Consultar un movimiento recurrente mío")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Movimiento recurrente encontrado"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario")
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public RecurringTransactionResponse findById(@AuthenticationPrincipal SecurityUser user,
                                                 @PathVariable Long id) {
        return recurringMapper.entityToDto(recurringService.findById(user.getId(), id));
    }

    @Operation(summary = "Crear un movimiento recurrente")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Recurrente creado; siempre nace activo", content = @Content(schema = @Schema(implementation = RecurringTransactionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o cuenta archivada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "La cuenta o la categoría no existen o no son del usuario")
    })
    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<RecurringTransactionResponse> create(@AuthenticationPrincipal SecurityUser user,
                                                               @Valid @RequestBody RecurringTransactionRequest request) {
        RecurringTransaction created = recurringService.create(user.getId(), recurringMapper.dtoToEntity(request),
                request.financialAccountId(), request.categoryId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        return ResponseEntity.created(location).body(recurringMapper.entityToDto(created));
    }

    @Operation(summary = "Actualizar un movimiento recurrente")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recurrente actualizado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, id que no es un número o cuenta archivada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "El recurrente, la cuenta o la categoría no existen o no son del usuario")
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public RecurringTransactionResponse update(@AuthenticationPrincipal SecurityUser user,
                                               @PathVariable Long id,
                                               @Valid @RequestBody RecurringTransactionUpdateRequest request) {
        RecurringTransaction updated = recurringService.update(user.getId(), id,
                recurringMapper.dtoToEntity(request), request.financialAccountId(), request.categoryId());
        return recurringMapper.entityToDto(updated);
    }

    @Operation(summary = "Eliminar un recurrente sin movimientos asociados")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Recurrente eliminado"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario"),
            @ApiResponse(responseCode = "409", description = "Tiene movimientos confirmados asociados")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user,
                                       @PathVariable Long id) {
        recurringService.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Confirmar una ocurrencia y crear su movimiento")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Movimiento creado; la próxima fecha del recurrente avanza", content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, id que no es un número, recurrente que no está activo, cuenta archivada, fecha posterior a hoy o soporte en un ingreso"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario"),
            @ApiResponse(responseCode = "409", description = "La ocurrencia no coincide con la próxima fecha, o otra solicitud ya la confirmó")
    })
    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<TransactionResponse> confirm(@AuthenticationPrincipal SecurityUser user,
                                                       @PathVariable Long id,
                                                       @Valid @RequestBody ConfirmRecurringRequest request) {
        Transaction confirmed = recurringService.confirm(user.getId(), id,
                transactionMapper.dtoToEntity(request), request.occurrence());
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/rest/transactions/{id}")
                .buildAndExpand(confirmed.getId())
                .toUri();
        return ResponseEntity.created(location).body(transactionMapper.entityToDto(confirmed));
    }
}
