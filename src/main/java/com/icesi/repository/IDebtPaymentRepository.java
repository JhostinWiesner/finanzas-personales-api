package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.icesi.model.DebtPayment;

public interface IDebtPaymentRepository extends JpaRepository<DebtPayment, Long> {

    List<DebtPayment> findByDebtIdAndDebtAccessAccountId(Long debtId, Long accessAccountId);

    Optional<DebtPayment> findByIdAndDebtIdAndDebtAccessAccountId(Long id, Long debtId, Long accessAccountId);

    boolean existsByDebtId(Long debtId);

    boolean existsByDebtIdAndDateBefore(Long debtId, LocalDate date);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM DebtPayment p WHERE p.debt.id = :debtId")
    BigDecimal sumByDebtId(@Param("debtId") Long debtId);
}
