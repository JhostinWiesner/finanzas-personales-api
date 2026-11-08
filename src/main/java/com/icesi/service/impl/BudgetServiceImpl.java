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
import com.icesi.service.IBudgetService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BudgetServiceImpl implements IBudgetService {

    private static final Character EXPENSE = 'G';
    private static final int MIN_MONTH = 1;
    private static final int MAX_MONTH = 12;
    private static final int MIN_YEAR = 1000;
    private static final int MAX_YEAR = 9999;

    private final IBudgetRepository budgetRepository;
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
        Category category = categoryRepository.findVisibleById(categoryId, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("Categoría con ID " + categoryId + " no encontrada."));
        if (!EXPENSE.equals(category.getType())) {
            throw new ValidationException("Solo se pueden presupuestar categorías de gasto.");
        }
        if (budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(
                accessAccountId, categoryId, budget.getMonth(), budget.getYear())) {
            throw new ConflictException("Ya existe un presupuesto para esa categoría en ese mes y año.");
        }
        AccessAccount owner = accountRepository.findById(accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("Cuenta de acceso no encontrada."));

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

    private void validatePeriod(Integer month, Integer year) {
        if (month != null && (month < MIN_MONTH || month > MAX_MONTH)) {
            throw new ValidationException("El mes debe estar entre 1 y 12.");
        }
        if (year != null && (year < MIN_YEAR || year > MAX_YEAR)) {
            throw new ValidationException("El año debe tener 4 dígitos.");
        }
    }
}
