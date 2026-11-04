package com.icesi.service;

import com.icesi.model.RecurringTransaction;
import com.icesi.model.Transaction;

import java.time.LocalDate;
import java.util.List;

public interface ITransactionService {

    List<Transaction> findAll(Long accessAccountId, Long financialAccountId, LocalDate from, LocalDate to);

    Transaction findById(Long accessAccountId, Long id);

    Transaction create(Long accessAccountId, Transaction transaction, Long financialAccountId, Long categoryId);

    Transaction update(Long accessAccountId, Long id, Transaction changes, Long financialAccountId, Long categoryId);

    void delete(Long accessAccountId, Long id);

    Transaction createFromRecurring(RecurringTransaction origin, Transaction draft);
}
