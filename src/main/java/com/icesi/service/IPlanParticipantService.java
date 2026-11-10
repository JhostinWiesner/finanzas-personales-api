package com.icesi.service;
import com.icesi.model.PlanParticipant;
import java.math.BigDecimal;
import java.util.List;
public interface IPlanParticipantService {
    List<PlanParticipant> findAll(Long accessAccountId, Long planId);
    PlanParticipant findById(Long accessAccountId, Long planId, Long id);
    List<PlanParticipant> findInvitations(Long accessAccountId);
    /**
     * Creates the supplied candidate when no membership exists; otherwise returns
     * the existing membership after reinvitation. A new candidate receives its id
     * only on creation, allowing the REST layer to distinguish 201 from 200.
     */
    PlanParticipant invite(
        Long accessAccountId, Long planId, PlanParticipant participant, String inviteeEmail);
    PlanParticipant updateGoal(Long accessAccountId, Long planId, Long id, BigDecimal individualGoal);
    PlanParticipant accept(Long accessAccountId, Long planId);
    PlanParticipant reject(Long accessAccountId, Long planId);
    PlanParticipant withdraw(Long accessAccountId, Long planId, Long id);
    PlanParticipant withdrawSelf(Long accessAccountId, Long planId);
}
