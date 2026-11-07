package com.icesi.service.impl;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Debt;
import com.icesi.model.DebtPayment;
import com.icesi.repository.IDebtPaymentRepository;
import com.icesi.repository.IDebtRepository;
import com.icesi.service.IDebtPaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DebtPaymentServiceImpl implements IDebtPaymentService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Bogota");
    private final IDebtRepository debtRepository;
    private final IDebtPaymentRepository paymentRepository;

    @Override
    public List<DebtPayment> findAll(Long accessAccountId, Long debtId) {
        findOwnedDebt(accessAccountId, debtId, false);
        return paymentRepository.findByDebtIdAndDebtAccessAccountId(debtId, accessAccountId);
    }

    @Override
    public DebtPayment findById(Long accessAccountId, Long debtId, Long id) {
        validateId(id);
        findOwnedDebt(accessAccountId, debtId, false);
        return findOwnedPayment(accessAccountId, debtId, id);
    }

    @Override
    @Transactional
    public DebtPayment create(Long accessAccountId, Long debtId, DebtPayment payment) {
        Debt debt = findOwnedDebt(accessAccountId, debtId, true);
        validatePayment(payment, debt);
        BigDecimal amount = payment.getAmount().setScale(2);
        BigDecimal newPaid = paymentRepository.sumByDebtId(debtId).add(amount);
        validatePaidAmount(debt, newPaid);

        DebtPayment created = DebtPayment.builder().debt(debt).amount(amount).date(payment.getDate()).build();
        DebtPayment saved = paymentRepository.save(created);
        updateDebtStatus(debt, newPaid);
        return saved;
    }

    @Override
    @Transactional
    public DebtPayment update(Long accessAccountId, Long debtId, Long id, DebtPayment changes) {
        validateId(id);
        Debt debt = findOwnedDebt(accessAccountId, debtId, true);
        DebtPayment payment = findOwnedPayment(accessAccountId, debtId, id);
        validatePayment(changes, debt);
        BigDecimal amount = changes.getAmount().setScale(2);
        BigDecimal newPaid = paymentRepository.sumByDebtId(debtId).subtract(payment.getAmount()).add(amount);
        validatePaidAmount(debt, newPaid);

        payment.setAmount(amount);
        payment.setDate(changes.getDate());
        DebtPayment saved = paymentRepository.save(payment);
        updateDebtStatus(debt, newPaid);
        return saved;
    }

    @Override
    @Transactional
    public void delete(Long accessAccountId, Long debtId, Long id) {
        validateId(id);
        Debt debt = findOwnedDebt(accessAccountId, debtId, true);
        DebtPayment payment = findOwnedPayment(accessAccountId, debtId, id);
        paymentRepository.delete(payment);
        paymentRepository.flush();
        updateDebtStatus(debt, paymentRepository.sumByDebtId(debtId));
    }

    private Debt findOwnedDebt(Long accessAccountId, Long debtId, boolean lock) {
        validateId(accessAccountId);
        validateId(debtId);
        return (lock ? debtRepository.findOwnedByIdForUpdate(debtId, accessAccountId)
                : debtRepository.findByIdAndAccessAccountId(debtId, accessAccountId))
                .orElseThrow(() -> new EntityNotFoundException("No se encontró la deuda."));
    }

    private DebtPayment findOwnedPayment(Long accessAccountId, Long debtId, Long id) {
        return paymentRepository.findByIdAndDebtIdAndDebtAccessAccountId(id, debtId, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró el abono."));
    }

    private void updateDebtStatus(Debt debt, BigDecimal paid) {
        debt.setStatus(debt.getTotalAmount().compareTo(paid) == 0 ? 'C' : 'P');
        debtRepository.save(debt);
    }

    private void validatePaidAmount(Debt debt, BigDecimal paid) {
        if (paid.compareTo(debt.getTotalAmount()) > 0) {
            throw new ValidationException("El abono no puede superar el saldo pendiente de la deuda.");
        }
    }

    private void validateId(Long id) {
        if (id == null || id <= 0) {
            throw new ValidationException("El identificador debe ser un número positivo.");
        }
    }

    private void validatePayment(DebtPayment payment, Debt debt) {
        if (payment == null) {
            throw new ValidationException("Los datos del abono son obligatorios.");
        }
        BigDecimal amount = payment.getAmount();
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2
                || amount.precision() - amount.scale() > 12) {
            throw new ValidationException("El monto debe ser positivo, con hasta 12 enteros y 2 decimales.");
        }
        LocalDate date = payment.getDate();
        if (date == null || date.isBefore(debt.getOriginDate()) || date.isAfter(LocalDate.now(BUSINESS_ZONE))) {
            throw new ValidationException("La fecha del abono debe estar entre el origen de la deuda y hoy.");
        }
    }
}
