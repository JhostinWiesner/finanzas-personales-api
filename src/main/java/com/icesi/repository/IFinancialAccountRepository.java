package com.icesi.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.FinancialAccount;

public interface IFinancialAccountRepository extends JpaRepository<FinancialAccount, Long> {

    Optional<FinancialAccount> findByIdAndAccessAccount_Id(Long id, Long accessAccountId);
}
