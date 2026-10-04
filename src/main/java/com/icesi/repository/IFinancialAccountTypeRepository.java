package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.FinancialAccountType;

public interface IFinancialAccountTypeRepository extends JpaRepository<FinancialAccountType, Long> {
    
}
