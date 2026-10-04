package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.Debt;

public interface IDebtRepository extends JpaRepository<Debt, Long> {
    
}
