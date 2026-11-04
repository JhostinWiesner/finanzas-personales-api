package com.icesi.service.impl;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.Transaction;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.ITransactionService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TransactionServiceImpl implements ITransactionService {

    private static final Character ARCHIVED = 'R';
    private static final Character INCOME = 'I';

    private final ITransactionRepository transactionRepository;
    private final IFinancialAccountRepository financialAccountRepository;
    private final ICategoryRepository categoryRepository;

    @Override
    public List<Transaction> findAll(Long accessAccountId, Long financialAccountId, LocalDate from, LocalDate to) {
        Specification<Transaction> filters = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(
                    root.get("financialAccount").get("accessAccount").get("id"), accessAccountId));
            if (financialAccountId != null) {
                predicates.add(builder.equal(root.get("financialAccount").get("id"), financialAccountId));
            }
            if (from != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.<LocalDate>get("date"), from));
            }
            if (to != null) {
                predicates.add(builder.lessThanOrEqualTo(root.<LocalDate>get("date"), to));
            }
            return builder.and(predicates.toArray(new Predicate[0]));
        };
        return transactionRepository.findAll(filters, Sort.by(Sort.Direction.DESC, "date"));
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
        FinancialAccount account = findOwnAccount(accessAccountId, financialAccountId);
        validateAccountIsActive(account);
        Category category = findVisibleCategory(accessAccountId, categoryId);
        validateDate(transaction.getDate());
        validateReceipt(category, transaction.getReceiptImage());

        transaction.setFinancialAccount(account);
        transaction.setCategory(category);
        transaction.setRecurringTransaction(null);
        return transactionRepository.save(transaction);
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

    private void validateDate(LocalDate date) {
        if (date.isAfter(LocalDate.now())) {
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
