package com.icesi.repository;

import com.icesi.model.PlanParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface IPlanParticipantRepository extends JpaRepository<PlanParticipant, Long> {
    Optional<PlanParticipant> findByPlanIdAndAccessAccountId(Long planId, Long accessAccountId);
    Optional<PlanParticipant> findByIdAndPlanId(Long id, Long planId);
    List<PlanParticipant> findByPlanId(Long planId);
    List<PlanParticipant> findByAccessAccountIdAndStatus(Long accessAccountId, String status);
    boolean existsByPlanIdAndAccessAccountId(Long planId, Long accessAccountId);
}
