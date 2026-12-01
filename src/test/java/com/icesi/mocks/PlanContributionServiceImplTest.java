package com.icesi.mocks;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.icesi.exception.*;
import com.icesi.model.*;
import com.icesi.repository.*;
import com.icesi.service.impl.PlanContributionServiceImpl;
import com.icesi.util.BusinessClock;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
@ExtendWith(MockitoExtension.class)
@DisplayName("M6 CA-15..23/32/33: aportes privados")
class PlanContributionServiceImplTest {
    @Mock ISavingsPlanRepository plans;
    @Mock IPlanParticipantRepository members;
    @Mock IPlanContributionRepository contributions;
    @Mock IFinancialAccountRepository accounts;
    /** 03:00Z = 22:00 del 14 de marzo de 2026 en Bogotá: UTC ya está en el día siguiente. */
    @Spy BusinessClock clock = new BusinessClock(Clock.fixed(Instant.parse("2026-03-15T03:00:00Z"), ZoneOffset.UTC));
    @InjectMocks PlanContributionServiceImpl service;
    AccessAccount actor = AccessAccount.builder().id(3L).build();
    SavingsPlan plan;
    PlanParticipant member;
    FinancialAccount account;
    PlanContribution contribution;
    @BeforeEach
    void setup() {
        plan = SavingsPlan.builder().id(1L).status('A').build();
        member = PlanParticipant.builder().id(7L).plan(plan).accessAccount(actor).status("accepted").build();
        account = FinancialAccount.builder().id(10L).accessAccount(actor).status('A').build();
        contribution = PlanContribution.builder()
                           .id(8L)
                           .planParticipant(member)
                           .financialAccount(account)
                           .amount(BigDecimal.TEN)
                           .date(clock.today())
                           .status('A')
                           .build();
    }
    void lock() {
        when(plans.findByIdForUpdate(1L)).thenReturn(Optional.of(plan));
    }
    void own() {
        lock();
        when(contributions.findByIdAndPlanParticipantPlanIdAndPlanParticipantAccessAccountId(8L, 1L, 3L))
            .thenReturn(Optional.of(contribution));
    }
    @Test
    @DisplayName("CA-15: crea aporte accepted con cuenta propia activa sin cerrar automáticamente")
    void create() {
        lock();
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        when(accounts.findById(10L)).thenReturn(Optional.of(account));
        when(contributions.save(any())).thenAnswer(i -> i.getArgument(0));
        var result = service.create(3L, 1L, contribution, 10L);
        assertEquals('A', result.getStatus());
        assertSame(member, result.getPlanParticipant());
        assertEquals('A', plan.getStatus());
    }
    @Test
    @DisplayName("CA-14/15: invited y withdrawn no crean aportes")
    void unaccepted() {
        lock();
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        for (var status : List.of("invited", "withdrawn", "rejected")) {
            member.setStatus(status);
            assertThrows(EntityNotFoundException.class, () -> service.create(3L, 1L, contribution, 10L));
        }
        verifyNoInteractions(accounts);
    }
    @Test
    @DisplayName("CA-16/17: cuenta ajena 404 e inactiva 400")
    void invalidAccount() {
        lock();
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        when(accounts.findById(10L)).thenReturn(Optional.of(account));
        account.setAccessAccount(AccessAccount.builder().id(99L).build());
        assertThrows(EntityNotFoundException.class, () -> service.create(3L, 1L, contribution, 10L));
        account.setAccessAccount(actor);
        account.setStatus('R');
        assertThrows(ValidationException.class, () -> service.create(3L, 1L, contribution, 10L));
    }
    @Test
    @DisplayName("CA-23/32: retirado retira aporte en C/R y retiro es idempotente")
    void withdraw() {
        own();
        when(contributions.save(contribution)).thenReturn(contribution);
        member.setStatus("withdrawn");
        plan.setStatus('C');
        assertEquals('R', service.withdraw(3L, 1L, 8L).getStatus());
        plan.setStatus('R');
        assertEquals('R', service.withdraw(3L, 1L, 8L).getStatus());
        verify(contributions, times(1)).save(contribution);
    }
    @Test
    @DisplayName("CA-32: PUT sobre R no reactiva y plan C no admite edición")
    void updateBlocked() {
        own();
        contribution.setStatus('R');
        assertThrows(ValidationException.class, () -> service.update(3L, 1L, 8L, contribution, 10L));
        contribution.setStatus('A');
        plan.setStatus('C');
        assertThrows(ValidationException.class, () -> service.update(3L, 1L, 8L, contribution, 10L));
    }
    @Test
    @DisplayName("CA-19: autor ajeno y padre incorrecto 404")
    void foreign() {
        lock();
        when(contributions.findByIdAndPlanParticipantPlanIdAndPlanParticipantAccessAccountId(8L, 1L, 3L))
            .thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.withdraw(3L, 1L, 8L));
    }
    @Test
    @DisplayName("CA-23: historial propio sobrevive reinvitación, no concede listado compartido")
    void history() {
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        member.setStatus("invited");
        when(contributions.findByPlanParticipantPlanIdAndPlanParticipantAccessAccountId(1L, 3L))
            .thenReturn(List.of(contribution));
        assertEquals(1, service.findAll(3L, 1L, true).size());
        when(plans.findVisibleById(1L, 3L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.findAll(3L, 1L, false));
        when(contributions.findByIdAndPlanParticipantPlanIdAndPlanParticipantAccessAccountId(8L, 1L, 3L))
            .thenReturn(Optional.of(contribution));
        assertSame(contribution, service.findById(3L, 1L, 8L));
    }
    @Test
    @DisplayName("CA-33: futuro y precisión inválida se rechazan")
    void invalidDate() {
        lock();
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        contribution.setDate(clock.today().plusDays(1));
        assertThrows(ValidationException.class, () -> service.create(3L, 1L, contribution, 10L));
        contribution.setDate(clock.today());
        contribution.setAmount(new BigDecimal("0.001"));
        assertThrows(ValidationException.class, () -> service.create(3L, 1L, contribution, 10L));
    }
    @Test
    @DisplayName("CA-03 / CA-07: a las 22:00 de Bogotá (UTC ya en D+1) un aporte fechado D+1 se rechaza")
    void rejectsTomorrowAtTenPmBogota() {
        lock();
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        contribution.setDate(LocalDate.of(2026, 3, 15));
        assertThrows(ValidationException.class, () -> service.create(3L, 1L, contribution, 10L));
        verify(contributions, never()).save(any());
    }
    @Test
    @DisplayName("CA-03 / CA-07: a las 22:00 de Bogotá (UTC ya en D+1) un aporte fechado D se acepta")
    void acceptsTodayAtTenPmBogota() {
        lock();
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        when(accounts.findById(10L)).thenReturn(Optional.of(account));
        when(contributions.save(any())).thenAnswer(i -> i.getArgument(0));
        contribution.setDate(LocalDate.of(2026, 3, 14));
        assertEquals(LocalDate.of(2026, 3, 14), service.create(3L, 1L, contribution, 10L).getDate());
    }
    @Test
    @DisplayName("CA-17: membresía retirada rechaza edición propia con 400")
    void withdrawnUpdate() {
        own();
        member.setStatus("withdrawn");
        assertThrows(ValidationException.class, () -> service.update(3L, 1L, 8L, contribution, 10L));
    }

    @Test
    @DisplayName("CA-17 / RN-10: un id de actor, de plan o de aporte nulo, cero o negativo es un 400 con el mensaje unificado")
    void rejectsNonPositiveIdsWithUnifiedMessage() {
        String message = "El identificador debe ser un número positivo.";
        for (Long invalid : new Long[]{null, 0L, -1L}) {
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findAll(invalid, 1L, false)).getMessage());
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findAll(3L, invalid, false)).getMessage());
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findById(3L, 1L, invalid)).getMessage());
        }
        verifyNoInteractions(plans, members, contributions, accounts);
    }
    @Test
    @DisplayName("CA-04 / C-02: la cuenta financiera de un aporte conserva su orden y sus mensajes propios")
    void accountLookupKeepsItsOwnMessagesAndOrder() {
        lock();
        when(members.findByPlanIdAndAccessAccountId(1L, 3L)).thenReturn(Optional.of(member));
        // 1) id no positivo: 400 con el mensaje unificado, sin consultar la cuenta
        for (Long invalid : new Long[]{null, 0L, -1L}) {
            var error = assertThrows(ValidationException.class, () -> service.create(3L, 1L, contribution, invalid));
            assertEquals("El identificador debe ser un número positivo.", error.getMessage());
        }
        verifyNoInteractions(accounts);
        // 2) cuenta ajena o inexistente: 404 con su mensaje propio
        account.setAccessAccount(AccessAccount.builder().id(99L).build());
        when(accounts.findById(10L)).thenReturn(Optional.of(account));
        var foreign = assertThrows(EntityNotFoundException.class, () -> service.create(3L, 1L, contribution, 10L));
        assertEquals("No se encontró la cuenta financiera.", foreign.getMessage());
        // 3) cuenta propia inactiva: 400 con su mensaje propio, después de encontrarla
        account.setAccessAccount(actor);
        account.setStatus('I');
        var inactive = assertThrows(ValidationException.class, () -> service.create(3L, 1L, contribution, 10L));
        assertEquals("La cuenta financiera debe estar activa.", inactive.getMessage());
        verify(contributions, never()).save(any());
    }
}
