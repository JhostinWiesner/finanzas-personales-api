package com.icesi.mocks;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.icesi.exception.*;
import com.icesi.model.*;
import com.icesi.repository.*;
import com.icesi.service.impl.SavingsPlanServiceImpl;
import com.icesi.util.BusinessClock;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("M6: creación, privacidad y progreso de planes")
class SavingsPlanServiceImplTest {
    @Mock ISavingsPlanRepository plans;
    @Mock IPlanParticipantRepository members;
    @Mock IPlanContributionRepository contributions;
    @Mock IAccessAccountRepository accounts;
    /** 03:00Z = 22:00 del 14 de marzo de 2026 en Bogotá: UTC ya está en el día siguiente. */
    @Spy BusinessClock clock = new BusinessClock(Clock.fixed(Instant.parse("2026-03-15T03:00:00Z"), ZoneOffset.UTC));
    @InjectMocks SavingsPlanServiceImpl service;
    AccessAccount owner = AccessAccount.builder().id(2L).fullName("Owner").build();
    SavingsPlan input() {
        return SavingsPlan.builder()
            .name("Viaje")
            .targetAmount(new BigDecimal("100000"))
            .targetDate(clock.today().plusDays(1))
            .shared('S')
            .build();
    }
    @Test
    @DisplayName("CA-01: crea propietario accepted e ignora campos de control")
    void createOwner() {
        when(accounts.findById(2L)).thenReturn(Optional.of(owner));
        when(plans.save(any())).thenAnswer(i -> {
            SavingsPlan p = i.getArgument(0);
            p.setId(1L);
            return p;
        });
        var p = input();
        p.setId(99L);
        p.setStatus('R');
        var result = service.create(2L, p);
        assertEquals(1L, result.getId());
        assertEquals('A', result.getStatus());
        assertSame(owner, result.getOwner());
        verify(members).save(argThat(
            m -> m.getPlan() == result && m.getAccessAccount() == owner && "accepted".equals(m.getStatus())));
    }
    @Test
    @DisplayName("CA-02/33: rechaza campos y calendario inválidos")
    void invalidCreation() {
        var p = input();
        p.setTargetDate(clock.today().minusDays(1));
        assertThrows(ValidationException.class, () -> service.create(2L, p));
        verifyNoInteractions(plans, members);
    }
    @Test
    @DisplayName("CA-06: ajeno no obtiene detalle ni progreso")
    void invisible() {
        when(plans.findVisibleById(1L, 3L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.findById(3L, 1L));
        assertThrows(EntityNotFoundException.class, () -> service.getProgress(3L, 1L));
    }
    @Test
    @DisplayName("CA-07/08: avance 50.00 y meta individual nula")
    void progress() {
        var p = input();
        p.setId(1L);
        when(plans.findVisibleById(1L, 2L)).thenReturn(Optional.of(p));
        when(contributions.sumActiveByPlanId(1L)).thenReturn(new BigDecimal("50000"));
        when(contributions.sumActiveByParticipantForPlan(1L)).thenReturn(List.of());
        when(members.findByPlanId(1L)).thenReturn(List.of(PlanParticipant.builder().id(7L).accessAccount(owner).build()));
        var result = service.getProgress(2L, 1L);
        assertEquals(new BigDecimal("50.00"), result.percentage());
        assertNull(result.participants().get(0).percentage());
        assertEquals(0, result.participants().get(0).accumulatedAmount().signum());
    }

    void owned(SavingsPlan p) {
        p.setId(1L);
        p.setOwner(owner);
        p.setStatus('A');
        when(plans.findByIdForUpdate(1L)).thenReturn(Optional.of(p));
    }
    @Test
    @DisplayName("CA-04/33: edición mantiene control y fecha vencida; meta no baja del acumulado")
    void update() {
        var p = input();
        p.setTargetDate(clock.today().minusDays(2));
        owned(p);
        var changes = input();
        changes.setTargetDate(p.getTargetDate());
        when(contributions.sumActiveByPlanId(1L)).thenReturn(BigDecimal.ZERO);
        when(plans.save(p)).thenReturn(p);
        assertSame(p, service.update(2L, 1L, changes));
        assertEquals('A', p.getStatus());
        changes.setTargetDate(p.getTargetDate().plusDays(1));
        assertThrows(ValidationException.class, () -> service.update(2L, 1L, changes));
        changes.setTargetDate(p.getTargetDate());
        when(contributions.sumActiveByPlanId(1L)).thenReturn(new BigDecimal("100001"));
        assertThrows(ValidationException.class, () -> service.update(2L, 1L, changes));
    }
    @Test
    @DisplayName("CA-04: modalidad no cambia con historial ni miembros adicionales")
    void modality() {
        var p = input();
        owned(p);
        var changes = input();
        changes.setShared('N');
        when(contributions.sumActiveByPlanId(1L)).thenReturn(BigDecimal.ZERO);
        when(contributions.existsByPlanParticipantPlanId(1L)).thenReturn(true);
        assertThrows(ValidationException.class, () -> service.update(2L, 1L, changes));
        when(contributions.existsByPlanParticipantPlanId(1L)).thenReturn(false);
        when(members.findByPlanId(1L))
            .thenReturn(List.of(PlanParticipant.builder()
                    .accessAccount(AccessAccount.builder().id(3L).build())
                    .status("invited")
                    .build()));
        assertThrows(ValidationException.class, () -> service.update(2L, 1L, changes));
    }
    @Test
    @DisplayName("CA-24/25/30: cierre manual exige meta; archivar conserva aportes")
    void lifecycle() {
        var p = input();
        owned(p);
        when(contributions.sumActiveByPlanId(1L)).thenReturn(new BigDecimal("99999"));
        assertThrows(ValidationException.class, () -> service.close(2L, 1L));
        when(contributions.sumActiveByPlanId(1L)).thenReturn(new BigDecimal("120000"));
        when(plans.save(p)).thenReturn(p);
        assertEquals('C', service.close(2L, 1L).getStatus());
        assertThrows(ValidationException.class, () -> service.update(2L, 1L, input()));
        assertEquals('R', service.archive(2L, 1L).getStatus());
        assertThrows(ValidationException.class, () -> service.archive(2L, 1L));
        verify(contributions, never()).save(any());
    }
    @Test
    @DisplayName("CA-26: elimina dueño y plan solo sin historial ni otras membresías")
    void delete() {
        var p = input();
        owned(p);
        var m = PlanParticipant.builder().accessAccount(owner).build();
        when(members.findByPlanId(1L)).thenReturn(List.of(m));
        service.delete(2L, 1L);
        var order = inOrder(members, plans);
        order.verify(members).delete(m);
        order.verify(members).flush();
        order.verify(plans).delete(p);
        when(contributions.existsByPlanParticipantPlanId(1L)).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.delete(2L, 1L));
    }
    @Test
    @DisplayName("CA-05: miembro visible 403 y ajeno 404 al administrar")
    void ownerPrivacy() {
        var p = input();
        owned(p);
        when(members.findByPlanIdAndAccessAccountId(1L, 3L))
            .thenReturn(Optional.of(PlanParticipant.builder().status("accepted").build()));
        assertThrows(
            org.springframework.security.access.AccessDeniedException.class, () -> service.close(3L, 1L));
        assertThrows(EntityNotFoundException.class, () -> service.archive(4L, 1L));
    }
    @Test
    @DisplayName("CA-05 / CA-07: a las 22:00 de Bogotá una meta fechada D todavía no venció y calcula el aporte mensual")
    void targetOnBusinessTodayIsNotExpired() {
        var p = input();
        p.setId(1L);
        p.setTargetDate(LocalDate.of(2026, 3, 14));
        when(plans.findVisibleById(1L, 2L)).thenReturn(Optional.of(p));
        when(contributions.sumActiveByPlanId(1L)).thenReturn(new BigDecimal("50000"));
        when(contributions.sumActiveByParticipantForPlan(1L)).thenReturn(List.of());
        when(members.findByPlanId(1L)).thenReturn(List.of());
        assertEquals(new BigDecimal("50000.00"), service.getProgress(2L, 1L).monthlyRequired());
    }
    @Test
    @DisplayName("CA-05 / CA-07: a las 22:00 de Bogotá una meta fechada D-1 ya venció y no calcula aporte mensual")
    void targetBeforeBusinessTodayIsExpired() {
        var p = input();
        p.setId(1L);
        p.setTargetDate(LocalDate.of(2026, 3, 13));
        when(plans.findVisibleById(1L, 2L)).thenReturn(Optional.of(p));
        when(contributions.sumActiveByPlanId(1L)).thenReturn(new BigDecimal("50000"));
        when(contributions.sumActiveByParticipantForPlan(1L)).thenReturn(List.of());
        when(members.findByPlanId(1L)).thenReturn(List.of());
        assertNull(service.getProgress(2L, 1L).monthlyRequired());
    }
    @Test
    @DisplayName("CA-05 / CA-07: a las 22:00 de Bogotá crear con fecha objetivo D se acepta y D-1 se rechaza")
    void createTargetDateBoundary() {
        when(accounts.findById(2L)).thenReturn(Optional.of(owner));
        when(plans.save(any())).thenAnswer(i -> i.getArgument(0));
        var today = input();
        today.setTargetDate(LocalDate.of(2026, 3, 14));
        assertEquals(LocalDate.of(2026, 3, 14), service.create(2L, today).getTargetDate());
        var yesterday = input();
        yesterday.setTargetDate(LocalDate.of(2026, 3, 13));
        assertThrows(ValidationException.class, () -> service.create(2L, yesterday));
    }
    @Test
    @DisplayName("CA-30: progreso superior a 100 no se limita")
    void overGoal() {
        var p = input();
        p.setId(1L);
        when(plans.findVisibleById(1L, 2L)).thenReturn(Optional.of(p));
        when(contributions.sumActiveByPlanId(1L)).thenReturn(new BigDecimal("120000"));
        when(contributions.sumActiveByParticipantForPlan(1L)).thenReturn(List.of());
        when(members.findByPlanId(1L)).thenReturn(List.of());
        assertEquals(new BigDecimal("120.00"), service.getProgress(2L, 1L).percentage());
    }

    @Test
    @DisplayName("CA-04/10: modalidad individual conserva membresías históricas sin aportes")
    void inactiveMembershipDoesNotBlockIndividualPlan() {
        var p = input();
        owned(p);
        var changes = input();
        changes.setShared('N');
        when(contributions.sumActiveByPlanId(1L)).thenReturn(BigDecimal.ZERO);
        when(members.findByPlanId(1L))
            .thenReturn(List.of(PlanParticipant.builder()
                    .accessAccount(AccessAccount.builder().id(3L).build())
                    .status("withdrawn")
                    .build()));
        when(plans.save(p)).thenReturn(p);
        assertEquals('N', service.update(2L, 1L, changes).getShared());
    }

    @Test
    @DisplayName("CA-17 / RN-10: un id de actor o de plan nulo, cero o negativo es un 400 con el mensaje unificado")
    void rejectsNonPositiveIdsWithUnifiedMessage() {
        String message = "El identificador debe ser un número positivo.";
        for (Long invalid : new Long[]{null, 0L, -1L}) {
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findAll(invalid)).getMessage());
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findById(invalid, 1L)).getMessage());
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findById(3L, invalid)).getMessage());
        }
        verifyNoInteractions(plans);
    }
}
