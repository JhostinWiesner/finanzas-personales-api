package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.DebtPayment;

public interface IDebtPaymentRepository extends JpaRepository<DebtPayment, Long> {
    
}
