package com.icesi.service;

import com.icesi.model.DebtPayment;

import java.util.List;

public interface IDebtPaymentService {
    List<DebtPayment> findAll(Long accessAccountId, Long debtId);
    DebtPayment findById(Long accessAccountId, Long debtId, Long id);
    DebtPayment create(Long accessAccountId, Long debtId, DebtPayment payment);
    DebtPayment update(Long accessAccountId, Long debtId, Long id, DebtPayment changes);
    void delete(Long accessAccountId, Long debtId, Long id);
}
