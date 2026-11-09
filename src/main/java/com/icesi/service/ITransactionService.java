package com.icesi.service;

import com.icesi.model.RecurringTransaction;
import com.icesi.model.Transaction;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;

public interface ITransactionService {

    Page<Transaction> findAll(Long accessAccountId, Long financialAccountId, Long categoryId, Character type,
                              LocalDate from, LocalDate to, Pageable pageable);

    Transaction findById(Long accessAccountId, Long id);

    Transaction create(Long accessAccountId, Transaction transaction, Long financialAccountId, Long categoryId);

    Transaction update(Long accessAccountId, Long id, Transaction changes, Long financialAccountId, Long categoryId);

    void delete(Long accessAccountId, Long id);

    Transaction createFromRecurring(RecurringTransaction origin, Transaction draft);
}
