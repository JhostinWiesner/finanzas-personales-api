package com.icesi.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.FinancialAccount;

public interface IFinancialAccountRepository extends JpaRepository<FinancialAccount, Long> {

    Optional<FinancialAccount> findByIdAndAccessAccount_Id(Long id, Long accessAccountId);

    @EntityGraph(attributePaths = "financialAccountType")
    List<FinancialAccount> findByAccessAccount_IdOrderByNameAsc(Long accessAccountId);

    @EntityGraph(attributePaths = "financialAccountType")
    List<FinancialAccount> findByAccessAccount_IdAndStatusOrderByNameAsc(Long accessAccountId, Character status);

    List<FinancialAccount> findByAccessAccount_IdAndStatusOrderByIdAsc(Long accessAccountId, Character status);

    boolean existsByFinancialAccountType_Id(Long financialAccountTypeId);
}
