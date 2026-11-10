package com.icesi.service.impl;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.RecurringTransaction;
import com.icesi.model.Transaction;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.ITransactionService;
import com.icesi.util.BusinessClock;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TransactionServiceImpl implements ITransactionService {

    private static final Character ARCHIVED = 'R';
    private static final Character INCOME = 'I';
    private static final Character EXPENSE = 'G';
    private static final Set<String> SORTABLE_PROPERTIES = Set.of("date", "amount");

    private final ITransactionRepository transactionRepository;
    private final IFinancialAccountRepository financialAccountRepository;
    private final ICategoryRepository categoryRepository;
    private final BusinessClock clock;

    private record Destination(FinancialAccount account, Category category) {
    }

    @Override
    public Page<Transaction> findAll(Long accessAccountId, Long financialAccountId, Long categoryId, Character type,
                                     LocalDate from, LocalDate to, Pageable pageable) {
        validateFilters(type, from, to, pageable.getSort());
        Specification<Transaction> filters = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(
                    root.get("financialAccount").get("accessAccount").get("id"), accessAccountId));
            if (financialAccountId != null) {
                predicates.add(builder.equal(root.get("financialAccount").get("id"), financialAccountId));
            }
            if (categoryId != null) {
                predicates.add(builder.equal(root.get("category").get("id"), categoryId));
            }
            if (type != null) {
                predicates.add(builder.equal(root.get("category").get("type"), type));
            }
            if (from != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.<LocalDate>get("date"), from));
            }
            if (to != null) {
                predicates.add(builder.lessThanOrEqualTo(root.<LocalDate>get("date"), to));
            }
            return builder.and(predicates.toArray(new Predicate[0]));
        };
        Sort sort = pageable.getSort().and(Sort.by(Sort.Direction.DESC, "id"));
        return transactionRepository.findAll(filters,
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort));
    }

    @Override
    public Transaction findById(Long accessAccountId, Long id) {
        return transactionRepository.findByIdAndFinancialAccount_AccessAccount_Id(id, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("Movimiento con ID " + id + " no encontrado."));
    }

    @Override
    @Transactional
    public Transaction create(Long accessAccountId, Transaction transaction,
                              Long financialAccountId, Long categoryId) {
        Destination destination = resolveDestination(accessAccountId, transaction, financialAccountId, categoryId);

        transaction.setFinancialAccount(destination.account());
        transaction.setCategory(destination.category());
        transaction.setRecurringTransaction(null);
        return transactionRepository.save(transaction);
    }

    @Override
    @Transactional
    public Transaction update(Long accessAccountId, Long id, Transaction changes,
                              Long financialAccountId, Long categoryId) {
        Transaction existing = findById(accessAccountId, id);
        validateAccountIsActive(existing.getFinancialAccount());
        Destination destination = resolveDestination(accessAccountId, changes, financialAccountId, categoryId);

        existing.setFinancialAccount(destination.account());
        existing.setCategory(destination.category());
        existing.setAmount(changes.getAmount());
        existing.setDate(changes.getDate());
        existing.setDescription(changes.getDescription());
        existing.setReceiptImage(changes.getReceiptImage());
        return transactionRepository.save(existing);
    }

    @Override
    @Transactional
    public void delete(Long accessAccountId, Long id) {
        Transaction existing = findById(accessAccountId, id);
        validateAccountIsActive(existing.getFinancialAccount());
        transactionRepository.delete(existing);
    }

    @Override
    @Transactional
    public Transaction createFromRecurring(RecurringTransaction origin, Transaction draft) {
        validateDate(draft.getDate());
        validateReceipt(origin.getCategory(), draft.getReceiptImage());

        draft.setFinancialAccount(origin.getFinancialAccount());
        draft.setCategory(origin.getCategory());
        draft.setRecurringTransaction(origin);
        if (draft.getDescription() == null || draft.getDescription().isBlank()) {
            draft.setDescription(origin.getDescription());
        }
        return transactionRepository.save(draft);
    }

    private Destination resolveDestination(Long accessAccountId, Transaction data,
                                           Long financialAccountId, Long categoryId) {
        FinancialAccount account = findOwnAccount(accessAccountId, financialAccountId);
        validateAccountIsActive(account);
        Category category = findVisibleCategory(accessAccountId, categoryId);
        validateDate(data.getDate());
        validateReceipt(category, data.getReceiptImage());
        return new Destination(account, category);
    }

    private FinancialAccount findOwnAccount(Long accessAccountId, Long financialAccountId) {
        return financialAccountRepository.findByIdAndAccessAccount_Id(financialAccountId, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Cuenta financiera con ID " + financialAccountId + " no encontrada."));
    }

    private Category findVisibleCategory(Long accessAccountId, Long categoryId) {
        return categoryRepository.findVisibleById(categoryId, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Categoría con ID " + categoryId + " no encontrada."));
    }

    private void validateAccountIsActive(FinancialAccount account) {
        if (ARCHIVED.equals(account.getStatus())) {
            throw new ValidationException("La cuenta financiera está archivada y no admite movimientos.");
        }
    }

    private void validateFilters(Character type, LocalDate from, LocalDate to, Sort sort) {
        if (type != null && !INCOME.equals(type) && !EXPENSE.equals(type)) {
            throw new ValidationException("El tipo debe ser I o G.");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationException("La fecha inicial no puede ser posterior a la final.");
        }
        for (Sort.Order order : sort) {
            if (!SORTABLE_PROPERTIES.contains(order.getProperty())) {
                throw new ValidationException("Solo se puede ordenar por date o amount.");
            }
        }
    }

    private void validateDate(LocalDate date) {
        if (date.isAfter(clock.today())) {
            throw new ValidationException("La fecha del movimiento no puede ser posterior a hoy.");
        }
    }

    private void validateReceipt(Category category, String receiptImage) {
        boolean hasReceipt = receiptImage != null && !receiptImage.isBlank();
        if (hasReceipt && INCOME.equals(category.getType())) {
            throw new ValidationException("El soporte solo aplica a movimientos de gasto.");
        }
    }
}
