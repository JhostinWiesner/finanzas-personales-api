package com.icesi.repository;

import com.icesi.model.PlanContribution;
import com.icesi.repository.projection.MonthAmountTotal;
import com.icesi.repository.projection.ParticipantContributionTotal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface IPlanContributionRepository extends JpaRepository<PlanContribution, Long> {
    List<PlanContribution> findByPlanParticipantPlanId(Long planId);
    List<PlanContribution> findByPlanParticipantPlanIdAndPlanParticipantAccessAccountId(Long planId, Long accessAccountId);
    Optional<PlanContribution> findByIdAndPlanParticipantPlanId(Long id, Long planId);
    Optional<PlanContribution> findByIdAndPlanParticipantPlanIdAndPlanParticipantAccessAccountId(Long id, Long planId, Long accessAccountId);
    boolean existsByPlanParticipantPlanId(Long planId);
    boolean existsByFinancialAccount_Id(Long financialAccountId);
    @Query("SELECT COALESCE(SUM(c.amount),0) FROM PlanContribution c WHERE c.planParticipant.plan.id=:planId AND c.status='A'")
    BigDecimal sumActiveByPlanId(@Param("planId") Long planId);
    @Query("SELECT COALESCE(SUM(c.amount),0) FROM PlanContribution c WHERE c.planParticipant.id=:participantId AND c.status='A'")
    BigDecimal sumActiveByParticipantId(@Param("participantId") Long participantId);
    @Query("SELECT c.planParticipant.id AS participantId, SUM(c.amount) AS total FROM PlanContribution c WHERE c.planParticipant.plan.id=:planId AND c.status='A' GROUP BY c.planParticipant.id")
    List<ParticipantContributionTotal> sumActiveByParticipantForPlan(@Param("planId") Long planId);
    @Query("SELECT COALESCE(SUM(c.amount),0) FROM PlanContribution c WHERE c.financialAccount.id=:financialAccountId AND c.status='A'")
    BigDecimal sumActiveContributionsByAccount(@Param("financialAccountId") Long financialAccountId);

    @Query("""
            SELECT EXTRACT(MONTH FROM c.date) AS month, SUM(c.amount) AS total FROM PlanContribution c
            WHERE c.planParticipant.accessAccount.id = :accessAccountId AND c.status = 'A'
              AND c.date BETWEEN :from AND :to
            GROUP BY EXTRACT(MONTH FROM c.date)
            """)
    List<MonthAmountTotal> sumActiveOwnByMonth(@Param("accessAccountId") Long accessAccountId,
                                               @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            SELECT COALESCE(SUM(c.amount), 0) FROM PlanContribution c
            WHERE c.planParticipant.accessAccount.id = :accessAccountId AND c.status = 'A' AND c.date < :before
            """)
    BigDecimal sumActiveOwnBefore(@Param("accessAccountId") Long accessAccountId,
                                  @Param("before") LocalDate before);
}
