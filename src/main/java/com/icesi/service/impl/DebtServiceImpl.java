package com.icesi.service.impl;

import com.icesi.service.result.DebtSummary;
import com.icesi.service.result.UpcomingDebt;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.transaction.annotation.Isolation;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Debt;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IDebtPaymentRepository;
import com.icesi.repository.IDebtRepository;
import com.icesi.repository.projection.DebtBalanceView;
import com.icesi.service.IDebtService;
import com.icesi.service.result.DebtBalance;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DebtServiceImpl implements IDebtService {

    private final IDebtRepository debtRepository;
    private final IDebtPaymentRepository paymentRepository;
    private final IAccessAccountRepository accountRepository;

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DebtSummary getSummary(Long accessAccountId) {
        validateId(accessAccountId);
        var today = LocalDate.now(ZoneId.of("America/Bogota"));
        var totals = debtRepository.findSummaryTotals(accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró la cuenta de acceso."));
        var entries = debtRepository.findPendingDueUntil(accessAccountId, today.plusDays(30)).stream()
                .map(d -> new UpcomingDebt(d.getDebtId(), d.getCounterparty(),
                        d.getType(), d.getDueDate(), d.getPendingAmount())).toList();
        return new DebtSummary(totals.getTotalOwed().setScale(2),
                totals.getTotalReceivable().setScale(2),
                entries.stream().filter(d -> d.dueDate().isBefore(today)).toList(),
                entries.stream().filter(d -> !d.dueDate().isBefore(today)).toList());
    }

    @Override
    public List<Debt> findAll(Long accessAccountId) {
        validateId(accessAccountId);
        return debtRepository.findByAccessAccountId(accessAccountId);
    }

    @Override
    public Debt findById(Long accessAccountId, Long id) {
        validateId(accessAccountId);
        validateId(id);
        return debtRepository.findByIdAndAccessAccountId(id, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró la deuda."));
    }

    @Override
    @Transactional
    public Debt create(Long accessAccountId, Debt debt) {
        validateId(accessAccountId);
        validateDebt(debt);
        AccessAccount owner = accountRepository.findById(accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró la cuenta de acceso."));
        Debt created = Debt.builder()
                .accessAccount(owner)
                .counterparty(debt.getCounterparty().trim())
                .type(debt.getType())
                .totalAmount(debt.getTotalAmount().setScale(2))
                .originDate(debt.getOriginDate())
                .dueDate(debt.getDueDate())
                .description(debt.getDescription())
                .status('P')
                .build();
        return debtRepository.save(created);
    }

    @Override
    @Transactional
    public Debt update(Long accessAccountId, Long id, Debt changes) {
        Debt debt = lockOwnedDebt(accessAccountId, id);
        validateDebt(changes);
        if (paymentRepository.existsByDebtIdAndDateBefore(id, changes.getOriginDate())) {
            throw new ValidationException("El origen no puede ser posterior a un abono existente.");
        }
        BigDecimal paid = paymentRepository.sumByDebtId(id);
        BigDecimal total = changes.getTotalAmount().setScale(2);
        if (total.compareTo(paid) < 0) {
            throw new ValidationException("El total no puede ser menor que el monto ya abonado.");
        }
        debt.setCounterparty(changes.getCounterparty().trim());
        debt.setType(changes.getType());
        debt.setTotalAmount(total);
        debt.setOriginDate(changes.getOriginDate());
        debt.setDueDate(changes.getDueDate());
        debt.setDescription(changes.getDescription());
        debt.setStatus(total.compareTo(paid) == 0 ? 'C' : 'P');
        return debtRepository.save(debt);
    }

    @Override
    @Transactional
    public void delete(Long accessAccountId, Long id) {
        Debt debt = lockOwnedDebt(accessAccountId, id);
        if (paymentRepository.existsByDebtId(id)) {
            throw new ConflictException("No se puede eliminar una deuda que tiene abonos.");
        }
        debtRepository.delete(debt);
    }

    @Override
    public DebtBalance getBalance(Long accessAccountId, Long id) {
        validateId(accessAccountId);
        validateId(id);
        DebtBalanceView snapshot = debtRepository.findBalanceByIdAndAccessAccountId(id, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró la deuda."));
        return new DebtBalance(snapshot.getDebtId(), snapshot.getTotalAmount(), snapshot.getPaidAmount(),
                snapshot.getPendingAmount(), snapshot.getStatus());
    }

    private Debt lockOwnedDebt(Long accessAccountId, Long id) {
        validateId(accessAccountId);
        validateId(id);
        return debtRepository.findOwnedByIdForUpdate(id, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró la deuda."));
    }

    private void validateId(Long id) {
        if (id == null || id <= 0) {
            throw new ValidationException("El identificador debe ser un número positivo.");
        }
    }

    private void validateDebt(Debt debt) {
        if (debt == null) {
            throw new ValidationException("Los datos de la deuda son obligatorios.");
        }
        if (debt.getCounterparty() == null || debt.getCounterparty().isBlank()
                || debt.getCounterparty().length() > 150) {
            throw new ValidationException("La contraparte es obligatoria y admite hasta 150 caracteres.");
        }
        if (debt.getType() == null || (debt.getType() != 'D' && debt.getType() != 'A')) {
            throw new ValidationException("El tipo de deuda debe ser D o A.");
        }
        BigDecimal total = debt.getTotalAmount();
        if (total == null || total.signum() <= 0 || total.scale() > 2
                || total.precision() - total.scale() > 12) {
            throw new ValidationException("El monto debe ser positivo, con hasta 12 enteros y 2 decimales.");
        }
        if (debt.getOriginDate() == null || debt.getDueDate() == null
                || debt.getDueDate().isBefore(debt.getOriginDate())) {
            throw new ValidationException("Las fechas son obligatorias y el vencimiento no puede ser anterior al origen.");
        }
        if (debt.getDescription() != null && debt.getDescription().length() > 255) {
            throw new ValidationException("La descripción admite hasta 255 caracteres.");
        }
    }
}
