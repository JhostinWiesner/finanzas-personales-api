package com.icesi.controller.rest;

import com.icesi.security.RequiresBaseCurrency;
import com.icesi.dto.response.ExpenseDistributionResponse;
import com.icesi.dto.response.IncomeExpenseComparisonResponse;
import com.icesi.dto.response.MonthlySummaryResponse;
import com.icesi.dto.response.SavingsEvolutionResponse;
import com.icesi.mapper.ReportMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.IReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Reportes", description = "Resumen del mes, distribución de gastos, ingresos contra gastos y evolución del ahorro")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequiresBaseCurrency
@RequestMapping("/rest/reports")
@RequiredArgsConstructor
public class ReportRestController {

    private final IReportService reportService;
    private final ReportMapper reportMapper;

    @Operation(summary = "Consultar el resumen del mes")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ingresos, gastos y balance del mes en curso, ejecución de los presupuestos del mes (con nivel de alerta) y deudas que vencen en los próximos 30 días"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping("/monthly-summary")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<MonthlySummaryResponse> getMonthlySummary(@AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(reportMapper.toResponse(reportService.getMonthlySummary(user.getId())));
    }

    @Operation(summary = "Consultar la distribución de gastos por categoría")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Total de gastos del mes y, por categoría, su monto y su porcentaje; sin mes o año se usa el actual"),
            @ApiResponse(responseCode = "400", description = "Mes fuera de 1 a 12, año que no tiene 4 dígitos o parámetros mal formados"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping("/expenses-by-category")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<ExpenseDistributionResponse> getExpenseDistribution(
            @AuthenticationPrincipal SecurityUser user,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(reportMapper.toResponse(
                reportService.getExpenseDistribution(user.getId(), month, year)));
    }

    @Operation(summary = "Comparar ingresos y gastos mes a mes")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Los doce meses del año con ingresos, gastos y balance de cada uno; sin año se usa el actual"),
            @ApiResponse(responseCode = "400", description = "Año que no tiene 4 dígitos o parámetro mal formado"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping("/income-vs-expenses")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<IncomeExpenseComparisonResponse> getIncomeExpenseComparison(
            @AuthenticationPrincipal SecurityUser user,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(reportMapper.toResponse(
                reportService.getIncomeExpenseComparison(user.getId(), year)));
    }

    @Operation(summary = "Consultar la evolución del ahorro")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Los doce meses del año con lo aportado en cada uno y lo acumulado; sin año se usa el actual"),
            @ApiResponse(responseCode = "400", description = "Año que no tiene 4 dígitos o parámetro mal formado"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No tiene el permiso requerido")
    })
    @GetMapping("/savings-evolution")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<SavingsEvolutionResponse> getSavingsEvolution(
            @AuthenticationPrincipal SecurityUser user,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(reportMapper.toResponse(
                reportService.getSavingsEvolution(user.getId(), year)));
    }
}
