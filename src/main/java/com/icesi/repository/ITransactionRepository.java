package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.Transaction;

public interface ITransactionRepository extends JpaRepository<Transaction, Long> {
    
}
