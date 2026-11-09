package com.icesi.service.impl;

import com.icesi.exception.ValidationException;
import com.icesi.repository.IDebtRepository;
import com.icesi.repository.IPlanContributionRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.repository.projection.CategoryExpenseTotal;
import com.icesi.repository.projection.MonthAmountTotal;
import com.icesi.repository.projection.MonthTypeAmountTotal;
import com.icesi.repository.projection.UpcomingDebtView;
import com.icesi.service.IBudgetService;
import com.icesi.service.IReportService;
import com.icesi.service.result.BudgetExecution;
import com.icesi.service.result.CategoryExpense;
import com.icesi.service.result.ExpenseDistribution;
import com.icesi.service.result.IncomeExpenseComparison;
import com.icesi.service.result.MonthlyIncomeExpense;
import com.icesi.service.result.MonthlySummary;
import com.icesi.service.result.MonthlySavings;
import com.icesi.service.result.SavingsEvolution;
import com.icesi.service.result.UpcomingDebt;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportServiceImpl implements IReportService {

    private static final Character INCOME = 'I';
    private static final Character EXPENSE = 'G';
    private static final int UPCOMING_DEBT_DAYS = 30;
    private static final int MONTHS_PER_YEAR = 12;
    private static final int MIN_MONTH = 1;
    private static final int MAX_MONTH = 12;
    private static final int MIN_YEAR = 1000;
    private static final int MAX_YEAR = 9999;
    private static final int AMOUNT_SCALE = 2;
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(AMOUNT_SCALE);
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Bogota");

    private final ITransactionRepository transactionRepository;
    private final IPlanContributionRepository contributionRepository;
    private final IDebtRepository debtRepository;
    private final IBudgetService budgetService;

    @Override
    public MonthlySummary getMonthlySummary(Long accessAccountId) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        YearMonth period = YearMonth.from(today);
        LocalDate from = period.atDay(1);
        LocalDate to = period.atEndOfMonth();

        BigDecimal income = scaled(transactionRepository.sumAmountByTypeAndPeriod(accessAccountId, INCOME, from, to));
        BigDecimal expense = scaled(transactionRepository.sumAmountByTypeAndPeriod(accessAccountId, EXPENSE, from, to));
        List<BudgetExecution> budgets = budgetService.getExecutions(
                accessAccountId, period.getMonthValue(), period.getYear());
        List<UpcomingDebt> upcomingDebts = debtRepository
                .findPendingDueUntil(accessAccountId, today.plusDays(UPCOMING_DEBT_DAYS)).stream()
                .map(this::toUpcomingDebt)
                .toList();

        return new MonthlySummary(period.getMonthValue(), period.getYear(), income, expense,
                income.subtract(expense), budgets, upcomingDebts);
    }

    @Override
    public ExpenseDistribution getExpenseDistribution(Long accessAccountId, Integer month, Integer year) {
        validateMonth(month);
        validateYear(year);
        YearMonth current = YearMonth.now(BUSINESS_ZONE);
        YearMonth period = YearMonth.of(year != null ? year : current.getYear(),
                month != null ? month : current.getMonthValue());

        List<CategoryExpenseTotal> rows = transactionRepository.sumExpensesByCategory(
                accessAccountId, period.atDay(1), period.atEndOfMonth());
        BigDecimal total = rows.stream()
                .map(CategoryExpenseTotal::getTotal)
                .reduce(ZERO, BigDecimal::add);

        List<CategoryExpense> categories = rows.stream()
                .map(row -> new CategoryExpense(row.getCategoryId(), row.getCategoryName(), row.getTotal(),
                        percentage(row.getTotal(), total)))
                .sorted(Comparator.comparing(CategoryExpense::amount).reversed()
                        .thenComparing(CategoryExpense::categoryName))
                .toList();

        return new ExpenseDistribution(period.getMonthValue(), period.getYear(), total, categories);
    }

    @Override
    public IncomeExpenseComparison getIncomeExpenseComparison(Long accessAccountId, Integer year) {
        int resolvedYear = resolveYear(year);
        List<MonthTypeAmountTotal> rows = transactionRepository.sumAmountByMonthAndType(
                accessAccountId, LocalDate.of(resolvedYear, 1, 1), LocalDate.of(resolvedYear, 12, 31));

        Map<Integer, BigDecimal> incomeByMonth = new HashMap<>();
        Map<Integer, BigDecimal> expenseByMonth = new HashMap<>();
        for (MonthTypeAmountTotal row : rows) {
            Map<Integer, BigDecimal> target = INCOME.equals(row.getType()) ? incomeByMonth : expenseByMonth;
            target.merge(row.getMonth(), row.getTotal(), BigDecimal::add);
        }

        List<MonthlyIncomeExpense> months = new ArrayList<>(MONTHS_PER_YEAR);
        for (int month = 1; month <= MONTHS_PER_YEAR; month++) {
            BigDecimal income = incomeByMonth.getOrDefault(month, ZERO);
            BigDecimal expense = expenseByMonth.getOrDefault(month, ZERO);
            months.add(new MonthlyIncomeExpense(month, income, expense, income.subtract(expense)));
        }
        return new IncomeExpenseComparison(resolvedYear, months);
    }

    @Override
    public SavingsEvolution getSavingsEvolution(Long accessAccountId, Integer year) {
        int resolvedYear = resolveYear(year);
        LocalDate yearFirst = LocalDate.of(resolvedYear, 1, 1);
        BigDecimal accumulated = contributionRepository.sumActiveOwnBefore(accessAccountId, yearFirst);
        Map<Integer, BigDecimal> contributedByMonth = new HashMap<>();
        for (MonthAmountTotal row : contributionRepository.sumActiveOwnByMonth(
                accessAccountId, yearFirst, LocalDate.of(resolvedYear, 12, 31))) {
            contributedByMonth.merge(row.getMonth(), row.getTotal(), BigDecimal::add);
        }

        List<MonthlySavings> months = new ArrayList<>(MONTHS_PER_YEAR);
        for (int month = 1; month <= MONTHS_PER_YEAR; month++) {
            BigDecimal contributed = contributedByMonth.getOrDefault(month, ZERO);
            accumulated = accumulated.add(contributed);
            months.add(new MonthlySavings(month, contributed, accumulated));
        }
        return new SavingsEvolution(resolvedYear, months);
    }

    private UpcomingDebt toUpcomingDebt(UpcomingDebtView view) {
        return new UpcomingDebt(view.getDebtId(), view.getCounterparty(), view.getType(), view.getDueDate(),
                view.getPendingAmount());
    }

    private BigDecimal scaled(BigDecimal amount) {
        return amount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    private int resolveYear(Integer year) {
        validateYear(year);
        return year != null ? year : YearMonth.now(BUSINESS_ZONE).getYear();
    }

    private BigDecimal percentage(BigDecimal amount, BigDecimal total) {
        return amount.multiply(ONE_HUNDRED).divide(total, AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    private void validateMonth(Integer month) {
        if (month != null && (month < MIN_MONTH || month > MAX_MONTH)) {
            throw new ValidationException("El mes debe estar entre 1 y 12.");
        }
    }

    private void validateYear(Integer year) {
        if (year != null && (year < MIN_YEAR || year > MAX_YEAR)) {
            throw new ValidationException("El año debe tener 4 dígitos.");
        }
    }
}
