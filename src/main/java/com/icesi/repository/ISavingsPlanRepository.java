package com.icesi.repository;

import com.icesi.model.SavingsPlan;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface ISavingsPlanRepository extends JpaRepository<SavingsPlan, Long> {
    Optional<SavingsPlan> findByIdAndOwnerId(Long id, Long accessAccountId);

    @Query("SELECT p FROM SavingsPlan p JOIN p.participants m WHERE p.id=:planId AND m.accessAccount.id=:accessAccountId AND m.status='accepted'")
    Optional<SavingsPlan> findVisibleById(@Param("planId") Long planId, @Param("accessAccountId") Long accessAccountId);

    @Query("SELECT p FROM SavingsPlan p JOIN p.participants m WHERE m.accessAccount.id=:accessAccountId AND m.status='accepted'")
    List<SavingsPlan> findVisibleByAccountId(@Param("accessAccountId") Long accessAccountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM SavingsPlan p WHERE p.id=:planId")
    Optional<SavingsPlan> findByIdForUpdate(@Param("planId") Long planId);
}
