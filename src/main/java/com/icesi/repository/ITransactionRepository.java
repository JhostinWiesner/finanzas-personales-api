package com.icesi.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.icesi.model.Transaction;

public interface ITransactionRepository
        extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByIdAndFinancialAccount_AccessAccount_Id(Long id, Long accessAccountId);

    boolean existsByRecurringTransaction_Id(Long recurringTransactionId);

    @Override
    @EntityGraph(attributePaths = {"financialAccount", "category"})
    List<Transaction> findAll(Specification<Transaction> spec, Sort sort);

    /** Signed sum of an account's transactions: income adds, expense subtracts. Used by IBalanceService. */
    @Query("""
            SELECT COALESCE(SUM(CASE WHEN c.type = 'I' THEN t.amount ELSE -t.amount END), 0)
            FROM Transaction t JOIN t.category c
            WHERE t.financialAccount.id = :financialAccountId
            """)
    BigDecimal sumSignedAmountByAccount(@Param("financialAccountId") Long financialAccountId);
}
