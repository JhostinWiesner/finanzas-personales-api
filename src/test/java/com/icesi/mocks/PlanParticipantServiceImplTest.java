package com.icesi.mocks;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.icesi.exception.*;
import com.icesi.model.*;
import com.icesi.repository.*;
import com.icesi.security.TestAccounts;
import com.icesi.service.PlanCurrencyPolicy;
import com.icesi.service.impl.PlanParticipantServiceImpl;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
@ExtendWith(MockitoExtension.class)
@DisplayName("M6 CA-10..14/23: participantes e invitaciones")
class PlanParticipantServiceImplTest {
    @Mock ISavingsPlanRepository plans;
    @Mock IPlanParticipantRepository members;
    @Mock IAccessAccountRepository accounts;
    @Spy PlanCurrencyPolicy currencyPolicy = new PlanCurrencyPolicy();
    @InjectMocks PlanParticipantServiceImpl service;
    AccessAccount owner = TestAccounts.withCurrency(AccessAccount.builder().id(2L).build(), "COP"),
                  guest = TestAccounts.withCurrency(AccessAccount.builder().id(3L).build(), "COP");
    SavingsPlan plan;
    PlanParticipant member;
    @BeforeEach
    void setup() {
        plan = SavingsPlan.builder().id(1L).owner(owner).shared('S').status('A').build();
        member = PlanParticipant.builder().id(7L).plan(plan).accessAccount(guest).status("invited").build();
    }
    void lock() {
        when(plans.findByIdForUpdate(1L)).thenReturn(Optional.of(plan));
    }
    @Test
    @DisplayName("CA-10: nueva invitación usa destinatario y estado invited")
    void invite() {
        lock();
        when(accounts.findByEmail("guest@icesi.edu.co")).thenReturn(Optional.of(guest));
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.empty());
        when(members.save(any())).thenAnswer(i -> i.getArgument(0));
        var input = PlanParticipant.builder().individualGoal(BigDecimal.TEN).build();
        assertSame(input, service.invite(2L, 1L, input, "guest@icesi.edu.co"));
        assertEquals("invited", input.getStatus());
        assertSame(guest, input.getAccessAccount());
    }
    @Test
    @DisplayName("CA-11: reinvita misma fila y conserva aportes; duplicado 409")
    void reinvite() {
        lock();
        when(accounts.findByEmail("guest@icesi.edu.co")).thenReturn(Optional.of(guest));
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        assertThrows(ConflictException.class,
            () -> service.invite(2L, 1L, new PlanParticipant(), "guest@icesi.edu.co"));
        member.setStatus("withdrawn");
        when(members.save(member)).thenReturn(member);
        assertSame(member, service.invite(2L, 1L, new PlanParticipant(), "guest@icesi.edu.co"));
        assertEquals("invited", member.getStatus());
        assertEquals(7L, member.getId());
    }
    @Test
    @DisplayName("CA-33 / CA-34: con otra moneda o sin ella no se invita ni se reactiva la membresía")
    void inviteWithIncompatibleCurrency() {
        lock();
        when(accounts.findByEmail("guest@icesi.edu.co")).thenReturn(Optional.of(guest));
        member.setStatus("withdrawn");
        guest.getUserSettings().setCurrencyCode("USD");
        assertThrows(ConflictException.class,
            () -> service.invite(2L, 1L, new PlanParticipant(), "guest@icesi.edu.co"));
        guest.setUserSettings(null);
        assertThrows(ConflictException.class,
            () -> service.invite(2L, 1L, new PlanParticipant(), "guest@icesi.edu.co"));
        assertEquals("withdrawn", member.getStatus());
        verify(members, never()).save(any());
    }
    @Test
    @DisplayName("CA-12: solo actor acepta su invitación pendiente")
    void accept() {
        lock();
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        when(members.save(member)).thenReturn(member);
        assertEquals("accepted", service.accept(3L, 1L).getStatus());
        assertThrows(ValidationException.class, () -> service.accept(3L, 1L));
        when(members.findByPlanIdAndAccessAccountId(1L, 4L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.reject(4L, 1L));
    }
    @Test
    @DisplayName("CA-14/23: retirarse conserva aportes A, propietario no se retira")
    void withdraw() {
        lock();
        member.setStatus("accepted");
        var c = PlanContribution.builder().status('A').build();
        member.getContributions().add(c);
        when(members.findByIdAndPlanId(7L, 1L)).thenReturn(Optional.of(member));
        when(members.save(member)).thenReturn(member);
        assertEquals("withdrawn", service.withdraw(2L, 1L, 7L).getStatus());
        assertEquals('A', c.getStatus());
        member.setAccessAccount(owner);
        assertThrows(ValidationException.class, () -> service.withdraw(2L, 1L, 7L));
    }
    @Test
    @DisplayName("CA-13: meta null permitida, negativa inválida y padre incorrecto 404")
    void goal() {
        lock();
        when(members.findByIdAndPlanId(7L, 1L)).thenReturn(Optional.of(member));
        when(members.save(member)).thenReturn(member);
        assertNull(service.updateGoal(2L, 1L, 7L, null).getIndividualGoal());
        assertThrows(ValidationException.class, () -> service.updateGoal(2L, 1L, 7L, BigDecimal.ZERO));
        assertThrows(EntityNotFoundException.class, () -> service.updateGoal(2L, 1L, 99L, null));
    }
    @Test
    @DisplayName("CA-10: plan individual o cerrado no permite invitar")
    void blockedInvite() {
        lock();
        plan.setShared('N');
        assertThrows(ValidationException.class,
            () -> service.invite(2L, 1L, new PlanParticipant(), "guest@icesi.edu.co"));
        plan.setShared('S');
        plan.setStatus('C');
        assertThrows(ValidationException.class,
            () -> service.invite(2L, 1L, new PlanParticipant(), "guest@icesi.edu.co"));
    }
    @Test
    @DisplayName("CA-06/12: lectura exige accepted e invitaciones se filtran por actor")
    void privacy() {
        when(plans.findVisibleById(1L, 3L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.findAll(3L, 1L));
        when(members.findByAccessAccountIdAndStatus(3L, "invited")).thenReturn(List.of(member));
        assertEquals(List.of(member), service.findInvitations(3L));
    }
    @Test
    @DisplayName("RN-01/CA-09: responder a un plan cerrado ajeno conserva 404")
    void outsiderCannotProbeClosedInvitation() {
        lock();
        plan.setStatus('C');
        lenient().when(members.findByPlanIdAndAccessAccountId(1L, 4L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.accept(4L, 1L));
        assertThrows(EntityNotFoundException.class, () -> service.reject(4L, 1L));
        verify(members, never()).save(any());
    }
    @Test
    @DisplayName("RN-01/CA-31: ajeno que adivina la membresía del propietario recibe 404")
    void outsiderCannotProbeOwnerMembership() {
        lock();
        member.setAccessAccount(owner);
        lenient().when(members.findByIdAndPlanId(7L, 1L)).thenReturn(Optional.of(member));
        lenient().when(plans.findVisibleById(1L, 4L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.withdraw(4L, 1L, 7L));
        assertEquals("invited", member.getStatus());
        verify(members, never()).save(any());
    }
    @Test
    @DisplayName("RN-01/CA-09: retirar en plan archivado ajeno conserva 404")
    void outsiderCannotProbeArchivedMembership() {
        lock();
        plan.setStatus('R');
        lenient().when(members.findByIdAndPlanId(7L, 1L)).thenReturn(Optional.of(member));
        lenient().when(plans.findVisibleById(1L, 4L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.withdraw(4L, 1L, 7L));
        verify(members, never()).save(any());
    }
    @Test
    @DisplayName("CA-25: invitado propio o propietario reciben 400 si el plan está cerrado")
    void authorizedActorSeesClosedPlanValidation() {
        lock();
        plan.setStatus('C');
        lenient().when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        lenient().when(members.findByIdAndPlanId(7L, 1L)).thenReturn(Optional.of(member));
        assertThrows(ValidationException.class, () -> service.accept(3L, 1L));
        assertThrows(ValidationException.class, () -> service.reject(3L, 1L));
        assertThrows(ValidationException.class, () -> service.withdraw(2L, 1L, 7L));
        verify(members, never()).save(any());
    }
    @Test
    @DisplayName("RN-07: participante aceptado no puede retirar membresías, ni la propia")
    void memberCannotWithdrawSelf() {
        lock();
        when(plans.findVisibleById(1L, 3L)).thenReturn(Optional.of(plan));
        assertThrows(AccessDeniedException.class, () -> service.withdraw(3L, 1L, 7L));
    }

    @Test
    @DisplayName("CA-17 / RN-10: un id de actor, de plan o de participante nulo, cero o negativo es un 400 con el mensaje unificado")
    void rejectsNonPositiveIdsWithUnifiedMessage() {
        String message = "El identificador debe ser un número positivo.";
        for (Long invalid : new Long[]{null, 0L, -1L}) {
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findInvitations(invalid)).getMessage());
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findAll(invalid, 1L)).getMessage());
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findAll(3L, invalid)).getMessage());
        }
        verifyNoInteractions(plans, members);
    }
}
