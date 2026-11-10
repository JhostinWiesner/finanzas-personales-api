package com.icesi.service.impl;

import com.icesi.exception.*;
import com.icesi.model.*;
import com.icesi.repository.*;
import com.icesi.service.ISavingsPlanService;
import com.icesi.service.result.*;
import com.icesi.util.BusinessClock;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SavingsPlanServiceImpl implements ISavingsPlanService {
    private final ISavingsPlanRepository plans;
    private final IPlanParticipantRepository members;
    private final IPlanContributionRepository contributions;
    private final IAccessAccountRepository accounts;
    private final BusinessClock clock;

    public List<SavingsPlan> findAll(Long actor) {
        validateId(actor);
        return plans.findVisibleByAccountId(actor);
    }
    public SavingsPlan findById(Long actor, Long id) {
        validateId(actor);
        validateId(id);
        return plans.findVisibleById(id, actor).orElseThrow(
            () -> new EntityNotFoundException("No se encontró el plan."));
    }
    @Transactional
    public SavingsPlan create(Long actor, SavingsPlan input) {
        validateId(actor);
        validatePlan(input, null);
        var owner = accounts.findById(actor).orElseThrow(
            () -> new EntityNotFoundException("No se encontró la cuenta de acceso."));
        var plan = SavingsPlan.builder()
                       .owner(owner)
                       .name(input.getName().trim())
                       .description(input.getDescription())
                       .targetAmount(input.getTargetAmount().setScale(2))
                       .targetDate(input.getTargetDate())
                       .shared(input.getShared())
                       .status('A')
                       .build();
        plan = plans.save(plan);
        members.save(PlanParticipant.builder().plan(plan).accessAccount(owner).status("accepted").build());
        return plan;
    }
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public PlanProgress getProgress(Long actor, Long id) {
        var plan = findById(actor, id);
        var totals = contributions.sumActiveByParticipantForPlan(id).stream().collect(
            Collectors.toMap(t -> t.getParticipantId(), t -> t.getTotal()));
        var progress =
            members.findByPlanId(id)
                .stream()
                .map(m -> {
                    var total = totals.getOrDefault(m.getId(), BigDecimal.ZERO);
                    return new ParticipantProgress(m.getId(), m.getAccessAccount().getFullName(), m.getIndividualGoal(), total,
                        m.getIndividualGoal() == null ? null : percentage(total, m.getIndividualGoal()));
                })
                .toList();
        var total = contributions.sumActiveByPlanId(id);
        var remaining = plan.getTargetAmount().subtract(total).max(BigDecimal.ZERO).setScale(2);
        return new PlanProgress(
            id, plan.getTargetAmount(), total, percentage(total, plan.getTargetAmount()), remaining,
            monthlyRequired(remaining, clock.today(), plan.getTargetDate()), progress);
    }

    static BigDecimal monthlyRequired(BigDecimal remaining, LocalDate today, LocalDate deadline) {
        if (deadline.isBefore(today)) return null;
        long months = Math.max(1L, java.time.temporal.ChronoUnit.MONTHS.between(today, deadline));
        return remaining.divide(BigDecimal.valueOf(months), 2, RoundingMode.CEILING);
    }
    @Transactional
    public SavingsPlan update(Long actor, Long id, SavingsPlan input) {
        var plan = lockOwned(actor, id);
        requireActive(plan);
        validatePlan(input, plan);
        if (input.getTargetAmount().compareTo(contributions.sumActiveByPlanId(id)) < 0)
            throw new ValidationException("La meta no puede ser menor que el acumulado activo.");
        if (!Objects.equals(plan.getShared(), input.getShared())) {
            if (contributions.existsByPlanParticipantPlanId(id))
                throw new ValidationException("La modalidad no cambia después de registrar aportes.");
            if (input.getShared() == 'N'
                && members.findByPlanId(id).stream().anyMatch(m
                    -> !Objects.equals(m.getAccessAccount().getId(), actor)
                        && ("invited".equals(m.getStatus()) || "accepted".equals(m.getStatus()))))
                throw new ValidationException("Un plan individual no admite otros participantes.");
        }
        plan.setName(input.getName().trim());
        plan.setDescription(input.getDescription());
        plan.setTargetAmount(input.getTargetAmount().setScale(2));
        plan.setTargetDate(input.getTargetDate());
        plan.setShared(input.getShared());
        return plans.save(plan);
    }
    @Transactional
    public void delete(Long actor, Long id) {
        var plan = lockOwned(actor, id);
        var participants = members.findByPlanId(id);
        if (contributions.existsByPlanParticipantPlanId(id) || participants.size() != 1
            || !Objects.equals(participants.get(0).getAccessAccount().getId(), actor))
            throw new ConflictException(
                "No se puede eliminar un plan con historial o participantes adicionales.");
        members.delete(participants.get(0));
        members.flush();
        plans.delete(plan);
    }
    @Transactional
    public SavingsPlan close(Long actor, Long id) {
        var plan = lockOwned(actor, id);
        requireActive(plan);
        if (contributions.sumActiveByPlanId(id).compareTo(plan.getTargetAmount()) < 0)
            throw new ValidationException("La meta todavía no se ha alcanzado.");
        plan.setStatus('C');
        return plans.save(plan);
    }
    @Transactional
    public SavingsPlan archive(Long actor, Long id) {
        var plan = lockOwned(actor, id);
        if (Objects.equals(plan.getStatus(), 'R'))
            throw new ValidationException("El plan ya está archivado.");
        plan.setStatus('R');
        return plans.save(plan);
    }
    private SavingsPlan lockOwned(Long actor, Long id) {
        validateId(actor);
        validateId(id);
        var p = plans.findByIdForUpdate(id).orElseThrow(
            () -> new EntityNotFoundException("No se encontró el plan."));
        if (!Objects.equals(p.getOwner().getId(), actor)) {
            if (members.findByPlanIdAndAccessAccountId(id, actor)
                    .filter(m -> "accepted".equals(m.getStatus()))
                    .isPresent())
                throw new AccessDeniedException("Solo el propietario puede administrar el plan.");
            throw new EntityNotFoundException("No se encontró el plan.");
        }
        return p;
    }
    private void requireActive(SavingsPlan p) {
        if (!Objects.equals(p.getStatus(), 'A'))
            throw new ValidationException("El plan debe estar activo.");
    }
    private void validateId(Long id) {
        if (id == null || id <= 0)
            throw new ValidationException("El identificador debe ser positivo.");
    }
    private BigDecimal percentage(BigDecimal total, BigDecimal target) {
        return total.multiply(new BigDecimal("100")).divide(target, 2, RoundingMode.HALF_UP);
    }
    private void validatePlan(SavingsPlan p, SavingsPlan previous) {
        if (p == null || p.getName() == null || p.getName().isBlank() || p.getName().length() > 100
            || p.getDescription() != null && p.getDescription().length() > 255)
            throw new ValidationException(
                "El nombre es obligatorio y los textos deben respetar su longitud máxima.");
        var amount = p.getTargetAmount();
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2
            || amount.precision() - amount.scale() > 12)
            throw new ValidationException("La meta debe ser positiva, con hasta 12 enteros y 2 decimales.");
        if (p.getShared() == null || p.getShared() != 'S' && p.getShared() != 'N')
            throw new ValidationException("El indicador compartido debe ser S o N.");
        if (p.getTargetDate() == null
            || p.getTargetDate().isBefore(clock.today())
                && (previous == null || !p.getTargetDate().equals(previous.getTargetDate())))
            throw new ValidationException("La fecha objetivo no puede ser pasada.");
    }
}
