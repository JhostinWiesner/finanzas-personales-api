package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Budget;
import com.icesi.model.Category;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IBudgetRepository;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.repository.projection.CategoryAmountTotal;
import com.icesi.service.IBudgetService;
import com.icesi.service.result.BudgetExecution;
import com.icesi.service.result.BudgetProposal;
import com.icesi.service.result.BudgetSuggestion;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BudgetServiceImpl implements IBudgetService {

    private static final Character EXPENSE = 'G';
    private static final int MIN_MONTH = 1;
    private static final int MAX_MONTH = 12;
    private static final int MIN_YEAR = 1000;
    private static final int MAX_YEAR = 9999;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Bogota");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final IBudgetRepository budgetRepository;
    private final ITransactionRepository transactionRepository;
    private final ICategoryRepository categoryRepository;
    private final IAccessAccountRepository accountRepository;

    @Override
    public List<Budget> findAll(Long accessAccountId, Integer month, Integer year) {
        validatePeriod(month, year);
        Specification<Budget> filters = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(root.get("accessAccount").get("id"), accessAccountId));
            if (month != null) {
                predicates.add(builder.equal(root.<Integer>get("month"), month));
            }
            if (year != null) {
                predicates.add(builder.equal(root.<Integer>get("year"), year));
            }
            return builder.and(predicates.toArray(new Predicate[0]));
        };
        Sort order = Sort.by(Sort.Direction.DESC, "year")
                .and(Sort.by(Sort.Direction.DESC, "month"))
                .and(Sort.by(Sort.Direction.ASC, "category.name"));
        return budgetRepository.findAll(filters, order);
    }

    @Override
    public Budget findById(Long accessAccountId, Long id) {
        return budgetRepository.findByIdAndAccessAccount_Id(id, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("Presupuesto con ID " + id + " no encontrado."));
    }

    @Override
    @Transactional
    public Budget create(Long accessAccountId, Budget budget, Long categoryId) {
        Category category = findBudgetableCategory(accessAccountId, categoryId);
        validateNotDuplicated(accessAccountId, categoryId, budget.getMonth(), budget.getYear());
        AccessAccount owner = findOwner(accessAccountId);

        budget.setAccessAccount(owner);
        budget.setCategory(category);
        return budgetRepository.save(budget);
    }

    @Override
    @Transactional
    public Budget update(Long accessAccountId, Long id, Budget changes) {
        Budget existing = findById(accessAccountId, id);
        existing.setCapAmount(changes.getCapAmount());
        return budgetRepository.save(existing);
    }

    @Override
    @Transactional
    public void delete(Long accessAccountId, Long id) {
        Budget existing = findById(accessAccountId, id);
        budgetRepository.delete(existing);
    }

    @Override
    public BudgetExecution getExecution(Long accessAccountId, Long id) {
        Budget budget = findById(accessAccountId, id);
        YearMonth period = YearMonth.of(budget.getYear(), budget.getMonth());
        BigDecimal consumed = transactionRepository.sumAmountByCategoryAndPeriod(
                accessAccountId, budget.getCategory().getId(), period.atDay(1), period.atEndOfMonth());
        return buildExecution(budget, consumed);
    }

    @Override
    public List<BudgetExecution> getExecutions(Long accessAccountId, Integer month, Integer year) {
        validatePeriod(month, year);
        YearMonth period = resolvePeriod(month, year);
        List<Budget> budgets = budgetRepository.findByAccessAccount_IdAndMonthAndYear(
                accessAccountId, period.getMonthValue(), period.getYear());
        if (budgets.isEmpty()) {
            return List.of();
        }
        List<Long> categoryIds = budgets.stream().map(budget -> budget.getCategory().getId()).toList();
        Map<Long, BigDecimal> consumedByCategory = transactionRepository.sumAmountByCategoriesAndPeriod(
                        accessAccountId, categoryIds, period.atDay(1), period.atEndOfMonth())
                .stream()
                .collect(Collectors.toMap(CategoryAmountTotal::getCategoryId, CategoryAmountTotal::getTotal));
        return budgets.stream()
                .sorted(Comparator.comparing(budget -> budget.getCategory().getName()))
                .map(budget -> buildExecution(budget,
                        consumedByCategory.getOrDefault(budget.getCategory().getId(), BigDecimal.ZERO)))
                .toList();
    }

    @Override
    public List<BudgetSuggestion> getSuggestions(Long accessAccountId, Integer month, Integer year) {
        validatePeriod(month, year);
        YearMonth period = resolvePeriod(month, year);
        if (budgetRepository.existsByAccessAccount_IdAndMonthAndYear(
                accessAccountId, period.getMonthValue(), period.getYear())) {
            return List.of();
        }
        YearMonth previous = period.minusMonths(1);
        return budgetRepository.findByAccessAccount_IdAndMonthAndYear(
                        accessAccountId, previous.getMonthValue(), previous.getYear())
                .stream()
                .filter(budget -> isVisible(budget.getCategory(), accessAccountId))
                .sorted(Comparator.comparing(budget -> budget.getCategory().getName()))
                .map(budget -> new BudgetSuggestion(budget.getCategory().getId(),
                        budget.getCategory().getName(), budget.getCapAmount()))
                .toList();
    }

    @Override
    @Transactional
    public List<Budget> confirmSuggestions(Long accessAccountId, Integer month, Integer year,
                                           List<BudgetProposal> proposals) {
        validatePeriod(month, year);
        AccessAccount owner = findOwner(accessAccountId);
        Set<Long> requestedCategories = new HashSet<>();
        List<Budget> budgets = new ArrayList<>();
        for (BudgetProposal proposal : proposals) {
            if (!requestedCategories.add(proposal.categoryId())) {
                throw new ConflictException(
                        "La categoría con ID " + proposal.categoryId() + " está repetida en la lista.");
            }
            Category category = findBudgetableCategory(accessAccountId, proposal.categoryId());
            validateNotDuplicated(accessAccountId, proposal.categoryId(), month, year);
            budgets.add(Budget.builder()
                    .accessAccount(owner)
                    .category(category)
                    .month(month)
                    .year(year)
                    .capAmount(proposal.capAmount())
                    .build());
        }
        return budgetRepository.saveAll(budgets);
    }

    private Category findBudgetableCategory(Long accessAccountId, Long categoryId) {
        Category category = categoryRepository.findVisibleById(categoryId, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("Categoría con ID " + categoryId + " no encontrada."));
        if (!EXPENSE.equals(category.getType())) {
            throw new ValidationException("Solo se pueden presupuestar categorías de gasto.");
        }
        return category;
    }

    private void validateNotDuplicated(Long accessAccountId, Long categoryId, Integer month, Integer year) {
        if (budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(
                accessAccountId, categoryId, month, year)) {
            throw new ConflictException("Ya existe un presupuesto para esa categoría en ese mes y año.");
        }
    }

    private AccessAccount findOwner(Long accessAccountId) {
        return accountRepository.findById(accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("Cuenta de acceso no encontrada."));
    }

    private boolean isVisible(Category category, Long accessAccountId) {
        return category.getAccessAccount() == null
                || accessAccountId.equals(category.getAccessAccount().getId());
    }

    private BudgetExecution buildExecution(Budget budget, BigDecimal consumed) {
        BigDecimal cap = budget.getCapAmount();
        BigDecimal percentage = consumed.multiply(HUNDRED).divide(cap, 2, RoundingMode.HALF_UP);
        return new BudgetExecution(budget.getId(), budget.getCategory().getId(), budget.getCategory().getName(),
                budget.getMonth(), budget.getYear(), cap, consumed, cap.subtract(consumed), percentage);
    }

    private YearMonth resolvePeriod(Integer month, Integer year) {
        YearMonth current = YearMonth.now(BUSINESS_ZONE);
        return YearMonth.of(year != null ? year : current.getYear(), month != null ? month : current.getMonthValue());
    }

    private void validatePeriod(Integer month, Integer year) {
        if (month != null && (month < MIN_MONTH || month > MAX_MONTH)) {
            throw new ValidationException("El mes debe estar entre 1 y 12.");
        }
        if (year != null && (year < MIN_YEAR || year > MAX_YEAR)) {
            throw new ValidationException("El año debe tener 4 dígitos.");
        }
    }
}
