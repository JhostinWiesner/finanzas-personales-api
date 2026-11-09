package com.icesi.controller.rest;

import com.icesi.dto.response.ExpenseDistributionResponse;
import com.icesi.dto.response.IncomeExpenseComparisonResponse;
import com.icesi.dto.response.MonthlySummaryResponse;
import com.icesi.dto.response.SavingsEvolutionResponse;
import com.icesi.mapper.ReportMapper;
import com.icesi.security.SecurityUser;
import com.icesi.service.IReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/rest/reports")
@RequiredArgsConstructor
public class ReportRestController {

    private final IReportService reportService;
    private final ReportMapper reportMapper;

    @GetMapping("/monthly-summary")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<MonthlySummaryResponse> getMonthlySummary(@AuthenticationPrincipal SecurityUser user) {
        return ResponseEntity.ok(reportMapper.toResponse(reportService.getMonthlySummary(user.getId())));
    }

    @GetMapping("/expenses-by-category")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<ExpenseDistributionResponse> getExpenseDistribution(
            @AuthenticationPrincipal SecurityUser user,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(reportMapper.toResponse(
                reportService.getExpenseDistribution(user.getId(), month, year)));
    }

    @GetMapping("/income-vs-expenses")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<IncomeExpenseComparisonResponse> getIncomeExpenseComparison(
            @AuthenticationPrincipal SecurityUser user,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(reportMapper.toResponse(
                reportService.getIncomeExpenseComparison(user.getId(), year)));
    }

    @GetMapping("/savings-evolution")
    @PreAuthorize("hasAuthority('FINANCE_READ')")
    public ResponseEntity<SavingsEvolutionResponse> getSavingsEvolution(
            @AuthenticationPrincipal SecurityUser user,
            @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(reportMapper.toResponse(
                reportService.getSavingsEvolution(user.getId(), year)));
    }
}
