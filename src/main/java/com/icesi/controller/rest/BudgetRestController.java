package com.icesi.controller.rest;

import com.icesi.security.RequiresBaseCurrency;
import com.icesi.dto.request.BudgetRequest;
import com.icesi.dto.request.BudgetUpdateRequest;
import com.icesi.dto.request.ConfirmBudgetSuggestionRequest;
import com.icesi.dto.response.BudgetExecutionResponse;
import com.icesi.dto.response.BudgetResponse;
import com.icesi.dto.response.BudgetSuggestionResponse;
import com.icesi.mapper.BudgetMapper;
import com.icesi.model.Budget;
import com.icesi.security.SecurityUser;
import com.icesi.service.IBudgetService;
import com.icesi.service.result.BudgetExecution;
import com.icesi.service.result.BudgetProposal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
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

@Tag(name = "Presupuestos", description = "Topes mensuales por categoría de gasto, su ejecución con nivel de alerta y la sugerencia del mes anterior")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiresBaseCurrency
@RequestMapping("/rest/budgets")
@RequiredArgsConstructor
public class BudgetRestController {

    private final IBudgetService budgetService;
    private final BudgetMapper mapper;

    @Operation(summary = "Listar mis presupuestos (filtro opcional por mes y año)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Presupuestos del usuario"),
            @ApiResponse(responseCode = "400", description = "Mes fuera de 1 a 12, año que no tiene 4 dígitos o parámetros mal formados"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public List<BudgetResponse> findAll(@AuthenticationPrincipal SecurityUser user,
                                        @RequestParam(name = "month", required = false) Integer month,
                                        @RequestParam(name = "year", required = false) Integer year) {
        return budgetService.findAll(user.getId(), month, year).stream()
                .map(mapper::entityToDto)
                .toList();
    }

    @Operation(summary = "Consultar un presupuesto mío")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Presupuesto encontrado"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario")
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public BudgetResponse findById(@AuthenticationPrincipal SecurityUser user,
                                   @PathVariable Long id) {
        return mapper.entityToDto(budgetService.findById(user.getId(), id));
    }

    @Operation(summary = "Crear el presupuesto de una categoría de gasto")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Presupuesto creado", content = @Content(schema = @Schema(implementation = BudgetResponse.class))),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o categoría que no es de gasto"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "La categoría no existe o no es visible para el usuario"),
            @ApiResponse(responseCode = "409", description = "Ya existe un presupuesto para esa categoría en ese mes y año")
    })
    @PostMapping
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<BudgetResponse> create(@AuthenticationPrincipal SecurityUser user,
                                                 @Valid @RequestBody BudgetRequest request) {
        Budget created = budgetService.create(user.getId(), mapper.dtoToEntity(request), request.categoryId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        return ResponseEntity.created(location).body(mapper.entityToDto(created));
    }

    @Operation(summary = "Actualizar el tope de un presupuesto")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tope actualizado; la categoría, el mes y el año no cambian"),
            @ApiResponse(responseCode = "400", description = "Tope inválido o id que no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario")
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public BudgetResponse update(@AuthenticationPrincipal SecurityUser user,
                                 @PathVariable Long id,
                                 @Valid @RequestBody BudgetUpdateRequest request) {
        Budget updated = budgetService.update(user.getId(), id, mapper.dtoToEntity(request));
        return mapper.entityToDto(updated);
    }

    @Operation(summary = "Eliminar un presupuesto")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Presupuesto eliminado"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario")
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal SecurityUser user,
                                       @PathVariable Long id) {
        budgetService.delete(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Consultar la ejecución de un presupuesto")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tope, consumido, disponible, porcentaje, nivel de alerta (OK, NEAR o EXCEEDED) y exceso sobre el tope"),
            @ApiResponse(responseCode = "400", description = "El id no es un número"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "No existe, o es de otro usuario")
    })
    @GetMapping("/{id}/execution")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public BudgetExecutionResponse getExecution(@AuthenticationPrincipal SecurityUser user,
                                                @PathVariable Long id) {
        return toResponse(budgetService.getExecution(user.getId(), id));
    }

    @Operation(summary = "Consultar la ejecución de los presupuestos de un mes")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Una entrada por presupuesto del mes, ordenadas por categoría; lista vacía si no hay presupuestos. Sin mes o año se usa el actual"),
            @ApiResponse(responseCode = "400", description = "Mes fuera de 1 a 12, año que no tiene 4 dígitos o parámetros mal formados"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping("/execution")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public List<BudgetExecutionResponse> getExecutions(@AuthenticationPrincipal SecurityUser user,
                                                       @RequestParam(name = "month", required = false) Integer month,
                                                       @RequestParam(name = "year", required = false) Integer year) {
        return budgetService.getExecutions(user.getId(), month, year).stream()
                .map(this::toResponse)
                .toList();
    }

    @Operation(summary = "Ver la sugerencia de presupuestos del mes anterior")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Propuestas con la categoría y el tope del mes anterior; lista vacía si el mes ya tiene presupuestos o el anterior no tenía"),
            @ApiResponse(responseCode = "400", description = "Mes fuera de 1 a 12, año que no tiene 4 dígitos o parámetros mal formados"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping("/suggestions")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public List<BudgetSuggestionResponse> getSuggestions(@AuthenticationPrincipal SecurityUser user,
                                                         @RequestParam(name = "month", required = false) Integer month,
                                                         @RequestParam(name = "year", required = false) Integer year) {
        return budgetService.getSuggestions(user.getId(), month, year).stream()
                .map(suggestion -> new BudgetSuggestionResponse(suggestion.categoryId(),
                        suggestion.categoryName(), suggestion.capAmount()))
                .toList();
    }

    @Operation(summary = "Confirmar la sugerencia y crear los presupuestos")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Presupuestos creados; si algo falla no se crea ninguno", content = @Content(array = @ArraySchema(schema = @Schema(implementation = BudgetResponse.class)))),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, lista vacía, mes o año inválidos, tope inválido o categoría que no es de gasto"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido"),
            @ApiResponse(responseCode = "404", description = "Alguna categoría no existe o no es visible para el usuario"),
            @ApiResponse(responseCode = "409", description = "Una categoría está repetida en la lista o ya tiene presupuesto en ese mes y año")
    })
    @PostMapping("/suggestions/confirm")
    @PreAuthorize("hasAuthority('FINANCE_WRITE')")
    public ResponseEntity<List<BudgetResponse>> confirmSuggestions(
            @AuthenticationPrincipal SecurityUser user,
            @Valid @RequestBody ConfirmBudgetSuggestionRequest request) {
        List<BudgetProposal> proposals = request.items().stream()
                .map(item -> new BudgetProposal(item.categoryId(), item.capAmount()))
                .toList();
        List<BudgetResponse> created = budgetService
                .confirmSuggestions(user.getId(), request.month(), request.year(), proposals).stream()
                .map(mapper::entityToDto)
                .toList();
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/rest/budgets")
                .queryParam("month", request.month())
                .queryParam("year", request.year())
                .build()
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    private BudgetExecutionResponse toResponse(BudgetExecution execution) {
        return new BudgetExecutionResponse(execution.budgetId(), execution.categoryId(),
                execution.categoryName(), execution.month(), execution.year(), execution.capAmount(),
                execution.consumedAmount(), execution.availableAmount(), execution.percentage(),
                execution.alertLevel().name(), execution.exceededAmount());
    }
}
