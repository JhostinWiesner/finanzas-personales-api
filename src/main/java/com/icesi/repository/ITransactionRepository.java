package com.icesi.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.icesi.model.Transaction;
import com.icesi.repository.projection.CategoryAmountTotal;
import com.icesi.repository.projection.CategoryExpenseTotal;
import com.icesi.repository.projection.MonthTypeAmountTotal;

public interface ITransactionRepository
        extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByIdAndFinancialAccount_AccessAccount_Id(Long id, Long accessAccountId);

    boolean existsByRecurringTransaction_Id(Long recurringTransactionId);

    boolean existsByFinancialAccount_Id(Long financialAccountId);

    boolean existsByCategory_Id(Long categoryId);

    @Override
    @EntityGraph(attributePaths = {"financialAccount", "category"})
    List<Transaction> findAll(Specification<Transaction> spec, Sort sort);

    @Override
    @EntityGraph(attributePaths = {"financialAccount", "category"})
    Page<Transaction> findAll(Specification<Transaction> spec, Pageable pageable);

    @Query("""
            SELECT COALESCE(SUM(CASE WHEN c.type = 'I' THEN t.amount ELSE -t.amount END), 0)
            FROM Transaction t JOIN t.category c
            WHERE t.financialAccount.id = :financialAccountId
            """)
    BigDecimal sumSignedAmountByAccount(@Param("financialAccountId") Long financialAccountId);

    @Query("""
            SELECT COALESCE(SUM(t.amount), 0)
            FROM Transaction t
            WHERE t.financialAccount.accessAccount.id = :accessAccountId
              AND t.category.id = :categoryId
              AND t.date BETWEEN :from AND :to
            """)
    BigDecimal sumAmountByCategoryAndPeriod(@Param("accessAccountId") Long accessAccountId,
                                            @Param("categoryId") Long categoryId,
                                            @Param("from") LocalDate from,
                                            @Param("to") LocalDate to);

    @Query("""
            SELECT t.category.id AS categoryId, SUM(t.amount) AS total
            FROM Transaction t
            WHERE t.financialAccount.accessAccount.id = :accessAccountId
              AND t.category.id IN :categoryIds
              AND t.date BETWEEN :from AND :to
            GROUP BY t.category.id
            """)
    List<CategoryAmountTotal> sumAmountByCategoriesAndPeriod(@Param("accessAccountId") Long accessAccountId,
                                                             @Param("categoryIds") Collection<Long> categoryIds,
                                                             @Param("from") LocalDate from,
                                                             @Param("to") LocalDate to);

    @Query("""
            SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t
            WHERE t.financialAccount.accessAccount.id = :accessAccountId
              AND t.category.type = :type
              AND t.date BETWEEN :from AND :to
            """)
    BigDecimal sumAmountByTypeAndPeriod(@Param("accessAccountId") Long accessAccountId,
                                        @Param("type") Character type,
                                        @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            SELECT t.category.id AS categoryId, t.category.name AS categoryName, SUM(t.amount) AS total
            FROM Transaction t
            WHERE t.financialAccount.accessAccount.id = :accessAccountId
              AND t.category.type = 'G'
              AND t.date BETWEEN :from AND :to
            GROUP BY t.category.id, t.category.name
            """)
    List<CategoryExpenseTotal> sumExpensesByCategory(@Param("accessAccountId") Long accessAccountId,
                                                     @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            SELECT EXTRACT(MONTH FROM t.date) AS month, t.category.type AS type, SUM(t.amount) AS total
            FROM Transaction t
            WHERE t.financialAccount.accessAccount.id = :accessAccountId
              AND t.date BETWEEN :from AND :to
            GROUP BY EXTRACT(MONTH FROM t.date), t.category.type
            """)
    List<MonthTypeAmountTotal> sumAmountByMonthAndType(@Param("accessAccountId") Long accessAccountId,
                                                       @Param("from") LocalDate from, @Param("to") LocalDate to);
}
