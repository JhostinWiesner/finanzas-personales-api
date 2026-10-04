package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.FinancialAccount;

public interface IFinancialAccountRepository extends JpaRepository<FinancialAccount, Long> {
    
}
