package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

import com.icesi.model.Debt;

public interface IDebtRepository extends JpaRepository<Debt, Long> {

    List<Debt> findByAccessAccountId(Long accessAccountId);

    Optional<Debt> findByIdAndAccessAccountId(Long id, Long accessAccountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Debt d WHERE d.id = :id AND d.accessAccount.id = :accessAccountId")
    Optional<Debt> findOwnedByIdForUpdate(@Param("id") Long id,
                                        @Param("accessAccountId") Long accessAccountId);
}
