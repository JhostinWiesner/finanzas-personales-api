package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.RecurringTransaction;
import com.icesi.model.Transaction;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.IRecurringTransactionRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.IRecurringTransactionService;
import com.icesi.service.ITransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RecurringTransactionServiceImpl implements IRecurringTransactionService {

    private static final Character ACTIVE = 'A';
    private static final Character ARCHIVED = 'R';
    private static final Set<Character> STATUSES = Set.of('A', 'S', 'B');

    private final IRecurringTransactionRepository recurringRepository;
    private final ITransactionRepository transactionRepository;
    private final IFinancialAccountRepository financialAccountRepository;
    private final ICategoryRepository categoryRepository;
    private final ITransactionService transactionService;

    @Override
    public List<RecurringTransaction> findAll(Long accessAccountId, Character status) {
        if (status == null) {
            return recurringRepository.findByFinancialAccount_AccessAccount_IdOrderByNextDateAsc(accessAccountId);
        }
        if (!STATUSES.contains(status)) {
            throw new ValidationException("El estado debe ser A, S o B.");
        }
        return recurringRepository.findByFinancialAccount_AccessAccount_IdAndStatusOrderByNextDateAsc(
                accessAccountId, status);
    }

    @Override
    public RecurringTransaction findById(Long accessAccountId, Long id) {
        return recurringRepository.findByIdAndFinancialAccount_AccessAccount_Id(id, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Movimiento recurrente con ID " + id + " no encontrado."));
    }

    @Override
    @Transactional
    public RecurringTransaction create(Long accessAccountId, RecurringTransaction recurring,
                                       Long financialAccountId, Long categoryId) {
        FinancialAccount account = findOwnAccount(accessAccountId, financialAccountId);
        if (ARCHIVED.equals(account.getStatus())) {
            throw new ValidationException("La cuenta financiera está archivada y no admite movimientos recurrentes.");
        }
        Category category = findVisibleCategory(accessAccountId, categoryId);

        recurring.setFinancialAccount(account);
        recurring.setCategory(category);
        recurring.setStatus(ACTIVE);
        return recurringRepository.save(recurring);
    }

    @Override
    @Transactional
    public RecurringTransaction update(Long accessAccountId, Long id, RecurringTransaction changes,
                                       Long financialAccountId, Long categoryId) {
        RecurringTransaction existing = findById(accessAccountId, id);
        FinancialAccount account = findOwnAccount(accessAccountId, financialAccountId);
        Category category = findVisibleCategory(accessAccountId, categoryId);

        existing.setFinancialAccount(account);
        existing.setCategory(category);
        existing.setName(changes.getName());
        existing.setDescription(changes.getDescription());
        existing.setAmount(changes.getAmount());
        existing.setFrequency(changes.getFrequency());
        existing.setCutoffDate(changes.getCutoffDate());
        existing.setNextDate(changes.getNextDate());
        existing.setStatus(changes.getStatus());
        return recurringRepository.save(existing);
    }

    @Override
    @Transactional
    public void delete(Long accessAccountId, Long id) {
        RecurringTransaction existing = findById(accessAccountId, id);
        if (transactionRepository.existsByRecurringTransaction_Id(existing.getId())) {
            throw new ConflictException(
                    "El movimiento recurrente tiene movimientos asociados y no se puede eliminar.");
        }
        recurringRepository.delete(existing);
    }

    @Override
    @Transactional
    public Transaction confirm(Long accessAccountId, Long id, Transaction draft, LocalDate occurrence) {
        RecurringTransaction recurring = findById(accessAccountId, id);
        if (!ACTIVE.equals(recurring.getStatus())) {
            throw new ValidationException("Solo se puede confirmar un movimiento recurrente activo.");
        }
        if (ARCHIVED.equals(recurring.getFinancialAccount().getStatus())) {
            throw new ValidationException("La cuenta financiera está archivada y no admite movimientos.");
        }
        if (!occurrence.equals(recurring.getNextDate())) {
            throw new ConflictException(
                    "La ocurrencia indicada no coincide con la próxima fecha del movimiento recurrente.");
        }

        Transaction created = transactionService.createFromRecurring(recurring, draft);

        LocalDate newNextDate = nextDateAfter(recurring.getNextDate(), recurring.getFrequency());
        if (recurringRepository.advanceNextDate(id, occurrence, newNextDate) == 0) {
            throw new ConflictException(
                    "El movimiento recurrente fue confirmado por otra solicitud. Consulte de nuevo.");
        }
        return created;
    }

    private LocalDate nextDateAfter(LocalDate date, String frequency) {
        return switch (frequency) {
            case "S" -> date.plusWeeks(1);
            case "Q" -> date.plusDays(15);
            case "M" -> date.plusMonths(1);
            case "T" -> date.plusMonths(3);
            case "SM" -> date.plusMonths(6);
            case "A" -> date.plusMonths(12);
            default -> throw new ValidationException("Frecuencia no válida: " + frequency + ".");
        };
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
}
