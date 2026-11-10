package com.icesi.service.impl;

import com.icesi.exception.*;
import com.icesi.model.*;
import com.icesi.repository.*;
import com.icesi.service.IPlanContributionService;
import com.icesi.util.BusinessClock;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlanContributionServiceImpl implements IPlanContributionService {
    private final ISavingsPlanRepository plans;
    private final IPlanParticipantRepository members;
    private final IPlanContributionRepository contributions;
    private final IFinancialAccountRepository accounts;
    private final BusinessClock clock;
    public List<PlanContribution> findAll(Long actor, Long planId, boolean mine) {
        validateId(actor);
        validateId(planId);
        if (mine) {
            members.findByPlanIdAndAccessAccountId(planId, actor)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró el plan."));
            return contributions.findByPlanParticipantPlanIdAndPlanParticipantAccessAccountId(planId, actor);
        }
        visible(actor, planId);
        return contributions.findByPlanParticipantPlanId(planId);
    }
    public PlanContribution findById(Long actor, Long planId, Long id) {
        validateId(actor);
        validateId(planId);
        validateId(id);
        var own = contributions.findByIdAndPlanParticipantPlanIdAndPlanParticipantAccessAccountId(
            id, planId, actor);
        if (own.isPresent())
            return own.get();
        visible(actor, planId);
        return contributions.findByIdAndPlanParticipantPlanId(id, planId)
            .orElseThrow(() -> new EntityNotFoundException("No se encontró el aporte."));
    }
    @Transactional
    public PlanContribution create(Long actor, Long planId, PlanContribution input, Long accountId) {
        var plan = lock(actor, planId);
        var member = accepted(actor, planId);
        active(plan);
        validateContribution(input);
        var account = account(actor, accountId);
        var result = PlanContribution.builder()
                         .planParticipant(member)
                         .financialAccount(account)
                         .amount(input.getAmount().setScale(2))
                         .date(input.getDate())
                         .status('A')
                         .build();
        return contributions.save(result);
    }
    @Transactional
    public PlanContribution update(Long actor, Long planId, Long id, PlanContribution input, Long accountId) {
        var plan = lock(actor, planId);
        var existing = owned(actor, planId, id);
        active(plan);
        if (!Objects.equals(existing.getStatus(), 'A'))
            throw new ValidationException("Un aporte retirado no se puede editar.");
        if (!"accepted".equals(existing.getPlanParticipant().getStatus()))
            throw new ValidationException("La membresía debe estar aceptada para editar aportes.");
        validateContribution(input);
        var account = account(actor, accountId);
        existing.setFinancialAccount(account);
        existing.setAmount(input.getAmount().setScale(2));
        existing.setDate(input.getDate());
        return contributions.save(existing);
    }
    @Transactional
    public PlanContribution withdraw(Long actor, Long planId, Long id) {
        lock(actor, planId);
        var c = owned(actor, planId, id);
        if (Objects.equals(c.getStatus(), 'R'))
            return c;
        c.setStatus('R');
        return contributions.save(c);
    }
    private SavingsPlan lock(Long actor, Long planId) {
        validateId(actor);
        validateId(planId);
        return plans.findByIdForUpdate(planId).orElseThrow(
            () -> new EntityNotFoundException("No se encontró el plan."));
    }
    private PlanContribution owned(Long actor, Long planId, Long id) {
        validateId(id);
        return contributions
            .findByIdAndPlanParticipantPlanIdAndPlanParticipantAccessAccountId(id, planId, actor)
            .orElseThrow(() -> new EntityNotFoundException("No se encontró el aporte."));
    }
    private PlanParticipant accepted(Long actor, Long planId) {
        return members.findByPlanIdAndAccessAccountId(planId, actor)
            .filter(m -> "accepted".equals(m.getStatus()))
            .orElseThrow(() -> new EntityNotFoundException("No se encontró la membresía aceptada."));
    }
    private void visible(Long actor, Long id) {
        plans.findVisibleById(id, actor).orElseThrow(
            () -> new EntityNotFoundException("No se encontró el plan."));
    }
    private FinancialAccount account(Long actor, Long id) {
        validateId(id);
        var a = accounts.findById(id)
                    .filter(v -> Objects.equals(v.getAccessAccount().getId(), actor))
                    .orElseThrow(() -> new EntityNotFoundException("No se encontró la cuenta financiera."));
        if (!Objects.equals(a.getStatus(), 'A'))
            throw new ValidationException("La cuenta financiera debe estar activa.");
        return a;
    }
    private void active(SavingsPlan p) {
        if (!Objects.equals(p.getStatus(), 'A'))
            throw new ValidationException("El plan debe estar activo.");
    }
    private void validateId(Long id) {
        if (id == null || id <= 0)
            throw new ValidationException("El identificador debe ser positivo.");
    }
    private void validateContribution(PlanContribution c) {
        if (c == null)
            throw new ValidationException("Los datos del aporte son obligatorios.");
        BigDecimal amount = c.getAmount();
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2
            || amount.precision() - amount.scale() > 12)
            throw new ValidationException("El monto debe ser positivo, con hasta 12 enteros y 2 decimales.");
        if (c.getDate() == null || c.getDate().isAfter(clock.today()))
            throw new ValidationException("La fecha del aporte no puede ser futura.");
    }
}
