package com.icesi.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.icesi.model.RecurringTransaction;

public interface IRecurringTransactionRepository extends JpaRepository<RecurringTransaction, Long> {

    Optional<RecurringTransaction> findByIdAndFinancialAccount_AccessAccount_Id(Long id, Long accessAccountId);

    boolean existsByFinancialAccount_Id(Long financialAccountId);

    boolean existsByCategory_Id(Long categoryId);

    @EntityGraph(attributePaths = {"financialAccount", "category"})
    List<RecurringTransaction> findByFinancialAccount_AccessAccount_IdOrderByNextDateAsc(Long accessAccountId);

    @EntityGraph(attributePaths = {"financialAccount", "category"})
    List<RecurringTransaction> findByFinancialAccount_AccessAccount_IdAndStatusOrderByNextDateAsc(
            Long accessAccountId, Character status);

    @Modifying
    @Query("""
            UPDATE RecurringTransaction r SET r.nextDate = :newNextDate
            WHERE r.id = :id AND r.nextDate = :expectedNextDate
            """)
    int advanceNextDate(@Param("id") Long id,
                        @Param("expectedNextDate") LocalDate expectedNextDate,
                        @Param("newNextDate") LocalDate newNextDate);
}
