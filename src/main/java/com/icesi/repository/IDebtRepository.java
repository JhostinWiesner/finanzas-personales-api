package com.icesi.repository;

import com.icesi.repository.projection.DebtSummaryTotals;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.icesi.model.Debt;
import com.icesi.repository.projection.DebtBalanceView;
import com.icesi.repository.projection.UpcomingDebtView;

public interface IDebtRepository extends JpaRepository<Debt, Long> {

    @Query("""
            SELECT COALESCE((SELECT SUM(d.totalAmount) FROM Debt d
                             WHERE d.accessAccount.id = :accessAccountId AND d.status = 'P' AND d.type = 'D'), 0)
                 - COALESCE((SELECT SUM(p.amount) FROM DebtPayment p
                             WHERE p.debt.accessAccount.id = :accessAccountId AND p.debt.status = 'P' AND p.debt.type = 'D'), 0) AS totalOwed,
                   COALESCE((SELECT SUM(d.totalAmount) FROM Debt d
                             WHERE d.accessAccount.id = :accessAccountId AND d.status = 'P' AND d.type = 'A'), 0)
                 - COALESCE((SELECT SUM(p.amount) FROM DebtPayment p
                             WHERE p.debt.accessAccount.id = :accessAccountId AND p.debt.status = 'P' AND p.debt.type = 'A'), 0) AS totalReceivable
            FROM AccessAccount a WHERE a.id = :accessAccountId
            """)
    Optional<DebtSummaryTotals> findSummaryTotals(
            @Param("accessAccountId") Long accessAccountId);

    List<Debt> findByAccessAccountId(Long accessAccountId);

    Optional<Debt> findByIdAndAccessAccountId(Long id, Long accessAccountId);

    @Query("""
            SELECT d.id AS debtId, d.totalAmount AS totalAmount,
                   COALESCE(SUM(p.amount), 0) AS paidAmount,
                   d.totalAmount - COALESCE(SUM(p.amount), 0) AS pendingAmount,
                   d.status AS status
            FROM Debt d LEFT JOIN d.payments p
            WHERE d.id = :id AND d.accessAccount.id = :accessAccountId
            GROUP BY d.id, d.totalAmount, d.status
            """)
    Optional<DebtBalanceView> findBalanceByIdAndAccessAccountId(@Param("id") Long id,
                                                              @Param("accessAccountId") Long accessAccountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Debt d WHERE d.id = :id AND d.accessAccount.id = :accessAccountId")
    Optional<Debt> findOwnedByIdForUpdate(@Param("id") Long id,
                                        @Param("accessAccountId") Long accessAccountId);

    @Query("""
            SELECT d.id AS debtId, d.counterparty AS counterparty, d.type AS type, d.dueDate AS dueDate,
                   d.totalAmount - COALESCE(SUM(p.amount), 0) AS pendingAmount
            FROM Debt d LEFT JOIN d.payments p
            WHERE d.accessAccount.id = :accessAccountId AND d.status = 'P' AND d.dueDate <= :limit
            GROUP BY d.id, d.counterparty, d.type, d.dueDate, d.totalAmount
            ORDER BY d.dueDate, d.id
            """)
    List<UpcomingDebtView> findPendingDueUntil(@Param("accessAccountId") Long accessAccountId,
                                               @Param("limit") LocalDate limit);
}
