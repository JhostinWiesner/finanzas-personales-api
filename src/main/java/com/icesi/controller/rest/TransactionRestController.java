package com.icesi.controller.rest;

import com.icesi.security.RequiresBaseCurrency;
import com.icesi.dto.request.TransactionRequest;
import com.icesi.dto.response.TransactionResponse;
import com.icesi.mapper.TransactionMapper;
import com.icesi.model.Transaction;
import com.icesi.security.SecurityUser;
import com.icesi.service.ITransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import jakarta.validation.Valid;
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
import java.time.LocalDate;

@Tag(name = "Movimientos", description = "Ingresos y gastos de la persona: listado paginado con filtros, consulta, registro, edición y borrado")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiresBaseCurrency
@RequestMapping("/rest/transactions")
@RequiredArgsConstructor
public class TransactionRestController {

    private final ITransactionService transactionService;
    private final TransactionMapper mapper;

    @Operation(summary = "Listar mis movimientos por páginas, con filtros y orden")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Página de movimientos del usuario; por defecto 20 por página, de la fecha más reciente a la más antigua"),
            @ApiResponse(responseCode = "400", description = "Tipo distinto de I o G, fecha inicial posterior a la final, orden distinto de date o amount, o parámetros mal formados"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public Page<TransactionResponse> findAll(@AuthenticationPrincipal SecurityUser user,
                                             @RequestParam(name = "accountId", required = false) Long accountId,
                                             @RequestParam(name = "categoryId", required = false) Long categoryId,
                                             @RequestParam(name = "type", required = false) Character type,
                                             @RequestParam(name = "from", required = false) LocalDate from,
                                             @RequestParam(name = "to", required = false) LocalDate to,
                                             @ParameterObject @PageableDefault(size = 20, sort = "date", direction = Sort.Direction.DESC)
                                             Pageable pageable) {
        return transactionService.findAll(user.getId(), accountId, categoryId, type, from, to, pageable)
                .map(mapper::entityToDto);
    }

    @Operation(summary = "Consultar un movimiento mío")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Movimiento encontrado"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario")
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public TransactionResponse findById(@AuthenticationPrincipal SecurityUser user,
                                        @PathVariable Long id) {
        return mapper.entityToDto(transactionService.findById(user.getId(), id));
    }

    @Operation(summary = "Registrar un movimiento")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Movimiento creado", content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, fecha posterior a hoy, soporte en un ingreso o cuenta archivada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "La cuenta o la categoría no existen o no son del usuario")
    })
    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<TransactionResponse> create(@AuthenticationPrincipal SecurityUser user,
                                                      @Valid @RequestBody TransactionRequest request) {
        Transaction created = transactionService.create(user.getId(), mapper.dtoToEntity(request),
                request.financialAccountId(), request.categoryId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        return ResponseEntity.created(location).body(mapper.entityToDto(created));
    }

    @Operation(summary = "Actualizar un movimiento")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Movimiento actualizado"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, id que no es un número, fecha posterior a hoy, soporte en un ingreso o cuenta archivada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "El movimiento, la cuenta o la categoría no existen o no son del usuario")
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public TransactionResponse update(@AuthenticationPrincipal SecurityUser user,
                                      @PathVariable Long id,
                                      @Valid @RequestBody TransactionRequest request) {
        Transaction updated = transactionService.update(user.getId(), id, mapper.dtoToEntity(request),
                request.financialAccountId(), request.categoryId());
        return mapper.entityToDto(updated);
    }

    @Operation(summary = "Eliminar un movimiento")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Movimiento eliminado"),
            @ApiResponse(responseCode = "400", description = "El id no es un número, o el movimiento está en una cuenta archivada"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user,
                                       @PathVariable Long id) {
        transactionService.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
