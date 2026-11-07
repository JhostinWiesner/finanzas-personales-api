package com.icesi.service;
import com.icesi.model.PlanContribution;
import java.util.List;
public interface IPlanContributionService {
    List<PlanContribution> findAll(Long accessAccountId, Long planId, boolean mine);
    PlanContribution findById(Long accessAccountId, Long planId, Long id);
    PlanContribution create(
        Long accessAccountId, Long planId, PlanContribution contribution, Long financialAccountId);
    PlanContribution update(
        Long accessAccountId, Long planId, Long id, PlanContribution changes, Long financialAccountId);
    PlanContribution withdraw(Long accessAccountId, Long planId, Long id);
}
