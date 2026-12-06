package com.icesi.service.impl;

import com.icesi.exception.*;
import com.icesi.model.*;
import com.icesi.repository.*;
import com.icesi.service.IPlanParticipantService;
import com.icesi.service.PlanCurrencyPolicy;
import com.icesi.util.IdPolicy;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlanParticipantServiceImpl implements IPlanParticipantService {
    private final ISavingsPlanRepository plans;
    private final IPlanParticipantRepository members;
    private final IAccessAccountRepository accounts;
    private final PlanCurrencyPolicy currencyPolicy;
    public List<PlanParticipant> findAll(Long actor, Long planId) {
        visible(actor, planId);
        return members.findByPlanId(planId);
    }
    public PlanParticipant findById(Long actor, Long planId, Long id) {
        visible(actor, planId);
        IdPolicy.requirePositive(id);
        return member(planId, id);
    }
    public List<PlanParticipant> findInvitations(Long actor) {
        IdPolicy.requirePositive(actor);
        return members.findByAccessAccountIdAndStatus(actor, "invited");
    }
    @Transactional
    public PlanParticipant invite(Long actor, Long planId, PlanParticipant candidate, String email) {
        var plan = lock(actor, planId);
        owner(actor, plan);
        active(plan);
        if (!Objects.equals(plan.getShared(), 'S'))
            throw new ValidationException("Un plan individual no admite invitaciones.");
        if (candidate == null)
            throw new ValidationException("Los datos de la invitación son obligatorios.");
        goal(candidate.getIndividualGoal());
        if (email == null || email.isBlank())
            throw new ValidationException("El correo del destinatario es obligatorio.");
        var recipient =
            accounts.findByEmail(email.trim())
                .orElseThrow(() -> new EntityNotFoundException("No se encontró el destinatario."));
        currencyPolicy.requireCompatible(plan.getOwner(), recipient);
        var existing = members.findByPlanIdAndAccessAccountId(planId, recipient.getId());
        PlanParticipant result;
        if (existing.isPresent()) {
            result = existing.get();
            if ("invited".equals(result.getStatus()) || "accepted".equals(result.getStatus()))
                throw new ConflictException("La persona ya está invitada o participa en el plan.");
        } else {
            result = candidate;
            result.setId(null);
            result.setPlan(plan);
            result.setAccessAccount(recipient);
        }
        result.setStatus("invited");
        result.setIndividualGoal(candidate.getIndividualGoal());
        return members.save(result);
    }
    @Transactional
    public PlanParticipant updateGoal(Long actor, Long planId, Long id, BigDecimal amount) {
        var plan = lock(actor, planId);
        owner(actor, plan);
        active(plan);
        IdPolicy.requirePositive(id);
        var m = member(planId, id);
        goal(amount);
        m.setIndividualGoal(amount);
        return members.save(m);
    }
    @Transactional
    public PlanParticipant accept(Long actor, Long planId) {
        return respond(actor, planId, "accepted");
    }
    @Transactional
    public PlanParticipant reject(Long actor, Long planId) {
        return respond(actor, planId, "rejected");
    }
    private PlanParticipant respond(Long actor, Long planId, String status) {
        var p = lock(actor, planId);
        var m = members.findByPlanIdAndAccessAccountId(planId, actor)
                    .orElseThrow(() -> new EntityNotFoundException("No se encontró la invitación."));
        active(p);
        if (!"invited".equals(m.getStatus()))
            throw new ValidationException("La invitación ya no está pendiente.");
        m.setStatus(status);
        return members.save(m);
    }
    @Transactional
    public PlanParticipant withdraw(Long actor, Long planId, Long id) {
        var p = lock(actor, planId);
        owner(actor, p);
        active(p);
        IdPolicy.requirePositive(id);
        var m = member(planId, id);
        if (Objects.equals(m.getAccessAccount().getId(), p.getOwner().getId()))
            throw new ValidationException("No se puede retirar al propietario.");
        m.setStatus("withdrawn");
        return members.save(m);
    }
    @Transactional
    public PlanParticipant withdrawSelf(Long actor, Long planId) {
        var plan = lock(actor, planId);
        var membership = members.findByPlanIdAndAccessAccountId(planId, actor)
            .orElseThrow(() -> new EntityNotFoundException("No se encontró el participante."));
        if (Objects.equals(plan.getOwner().getId(), actor)) {
            throw new ValidationException("No se puede retirar al propietario.");
        }
        active(plan);
        if ("withdrawn".equals(membership.getStatus())) return membership;
        if (!"accepted".equals(membership.getStatus())) {
            throw new ValidationException("Solo un participante aceptado puede retirarse voluntariamente.");
        }
        membership.setStatus("withdrawn");
        return members.save(membership);
    }

    private PlanParticipant member(Long planId, Long id) {
        return members.findByIdAndPlanId(id, planId)
            .orElseThrow(() -> new EntityNotFoundException("No se encontró el participante."));
    }
    private SavingsPlan lock(Long actor, Long id) {
        IdPolicy.requirePositive(actor);
        IdPolicy.requirePositive(id);
        return plans.findByIdForUpdate(id).orElseThrow(
            () -> new EntityNotFoundException("No se encontró el plan."));
    }
    private void visible(Long actor, Long id) {
        IdPolicy.requirePositive(actor);
        IdPolicy.requirePositive(id);
        plans.findVisibleById(id, actor).orElseThrow(
            () -> new EntityNotFoundException("No se encontró el plan."));
    }
    private void owner(Long actor, SavingsPlan p) {
        if (!Objects.equals(p.getOwner().getId(), actor)) {
            visible(actor, p.getId());
            throw new AccessDeniedException("Solo el propietario puede administrar participantes.");
        }
    }
    private void active(SavingsPlan p) {
        if (!Objects.equals(p.getStatus(), 'A'))
            throw new ValidationException("El plan debe estar activo.");
    }
    private void goal(BigDecimal amount) {
        if (amount != null
            && (amount.signum() <= 0 || amount.scale() > 2 || amount.precision() - amount.scale() > 12))
            throw new ValidationException(
                "La meta individual debe ser positiva, con hasta 12 enteros y 2 decimales.");
    }
}
