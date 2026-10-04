package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.RecurringTransaction;

public interface IRecurringTransactionRepository extends JpaRepository<RecurringTransaction, Long> {
    
}
