package com.icesi.service;

import com.icesi.model.RecurringTransaction;
import com.icesi.model.Transaction;

import java.time.LocalDate;
import java.util.List;

public interface IRecurringTransactionService {

    List<RecurringTransaction> findAll(Long accessAccountId, Character status);

    RecurringTransaction findById(Long accessAccountId, Long id);

    RecurringTransaction create(Long accessAccountId, RecurringTransaction recurring,
                                Long financialAccountId, Long categoryId);

    RecurringTransaction update(Long accessAccountId, Long id, RecurringTransaction changes,
                                Long financialAccountId, Long categoryId);

    void delete(Long accessAccountId, Long id);

    Transaction confirm(Long accessAccountId, Long id, Transaction draft, LocalDate occurrence);
}
