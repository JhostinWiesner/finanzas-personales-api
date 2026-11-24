package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Debt;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IDebtPaymentRepository;
import com.icesi.repository.IDebtRepository;
import com.icesi.repository.projection.DebtBalanceView;
import com.icesi.repository.projection.DebtSummaryTotals;
import com.icesi.repository.projection.UpcomingDebtView;
import com.icesi.service.impl.DebtServiceImpl;
import com.icesi.service.result.DebtBalance;
import com.icesi.service.result.DebtSummary;
import com.icesi.util.BusinessClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Servicio de deudas: propiedad, saldo y reglas de edición")
class DebtServiceImplTest {

    @Mock private IDebtRepository debtRepository;
    @Mock private IDebtPaymentRepository paymentRepository;
    @Mock private IAccessAccountRepository accountRepository;
    /** 03:00Z = 22:00 del 14 de marzo de 2026 en Bogotá: UTC ya está en el día siguiente. */
    @Spy private BusinessClock clock = new BusinessClock(Clock.fixed(Instant.parse("2026-03-15T03:00:00Z"), ZoneOffset.UTC));
    @InjectMocks private DebtServiceImpl service;
    private AccessAccount owner;
    private Debt debt;

    @BeforeEach
    void setUp() {
        owner = AccessAccount.builder().id(2L).build();
        debt = validDebt();
        debt.setId(10L);
        debt.setAccessAccount(owner);
    }

    @Test
    @DisplayName("CA-01: devuelve únicamente las deudas consultadas para el actor")
    void shouldListOwnedDebts() {
        when(debtRepository.findByAccessAccountId(2L)).thenReturn(List.of(debt));
        assertEquals(List.of(debt), service.findAll(2L));
        verify(debtRepository).findByAccessAccountId(2L);
    }

    @Test
    @DisplayName("CA-01: devuelve una lista vacía cuando no tiene deudas")
    void shouldReturnEmptyList() {
        assertTrue(service.findAll(2L).isEmpty());
    }

    @Test
    @DisplayName("CA-02: obtiene una deuda propia por id")
    void shouldFindOwnedDebt() {
        when(debtRepository.findByIdAndAccessAccountId(10L, 2L)).thenReturn(Optional.of(debt));
        assertSame(debt, service.findById(2L, 10L));
    }

    @Test
    @DisplayName("CA-04: una deuda inexistente o ajena no se devuelve")
    void shouldRejectUnknownDebt() {
        assertThrows(EntityNotFoundException.class, () -> service.findById(2L, 99L));
        assertThrows(EntityNotFoundException.class, () -> service.getBalance(2L, 99L));
    }

    @Test
    @DisplayName("CA-05: crea con propietario autenticado y estado P, ignorando id y relaciones de entrada")
    void shouldCreatePendingDebtWithServerControlledFields() {
        Debt input = validDebt();
        input.setId(900L);
        input.setStatus('C');
        input.setAccessAccount(AccessAccount.builder().id(99L).build());
        input.setCounterparty("  Librería  ");
        input.setTotalAmount(new BigDecimal("100000"));
        when(accountRepository.findById(2L)).thenReturn(Optional.of(owner));
        when(debtRepository.save(any(Debt.class))).thenAnswer(i -> i.getArgument(0));

        Debt result = service.create(2L, input);

        assertNull(result.getId());
        assertSame(owner, result.getAccessAccount());
        assertEquals('P', result.getStatus());
        assertEquals("Librería", result.getCounterparty());
        assertEquals(new BigDecimal("100000.00"), result.getTotalAmount());
        assertNotSame(input, result);
    }

    @Test
    @DisplayName("CA-05: rechaza creación si no existe el propietario")
    void shouldRejectMissingOwner() {
        assertThrows(EntityNotFoundException.class, () -> service.create(2L, validDebt()));
        verify(debtRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-05/21: admite deuda por cobrar, monto máximo y vencimiento igual al origen")
    void shouldAllowReceivableAndInclusiveBoundaries() {
        Debt input = validDebt();
        input.setType('A');
        input.setTotalAmount(new BigDecimal("999999999999.99"));
        input.setDescription("x".repeat(255));
        input.setOriginDate(LocalDate.of(2099, 1, 1));
        input.setDueDate(input.getOriginDate());
        when(accountRepository.findById(2L)).thenReturn(Optional.of(owner));
        when(debtRepository.save(any(Debt.class))).thenAnswer(i -> i.getArgument(0));
        Debt result = service.create(2L, input);
        assertEquals('A', result.getType());
        assertEquals(input.getTotalAmount(), result.getTotalAmount());
        assertEquals(input.getOriginDate(), result.getDueDate());
    }

    @Test
    @DisplayName("CA-07: reemplaza los campos editables válidos y conserva una deuda sin abonos pendiente")
    void shouldReplaceEditableFieldsWithoutPayments() {
        when(debtRepository.findOwnedByIdForUpdate(10L, 2L)).thenReturn(Optional.of(debt));
        when(paymentRepository.sumByDebtId(10L)).thenReturn(BigDecimal.ZERO);
        when(debtRepository.save(debt)).thenReturn(debt);
        Debt input = validDebt();
        input.setCounterparty("  Nueva contraparte  ");
        input.setType('A');
        input.setDescription("Nuevo detalle");
        input.setOriginDate(LocalDate.of(2026, 10, 1));
        input.setDueDate(LocalDate.of(2026, 10, 30));
        Debt result = service.update(2L, 10L, input);
        assertEquals("Nueva contraparte", result.getCounterparty());
        assertEquals('A', result.getType());
        assertEquals("Nuevo detalle", result.getDescription());
        assertEquals(input.getOriginDate(), result.getOriginDate());
        assertEquals(input.getDueDate(), result.getDueDate());
        assertEquals('P', result.getStatus());
    }

    @ParameterizedTest(name = "CA-06: {0}")
    @MethodSource("invalidChanges")
    @DisplayName("CA-06/21: valida campos también al llamar directamente al servicio")
    void shouldRejectInvalidCreation(String name, Consumer<Debt> change) {
        Debt input = validDebt();
        change.accept(input);
        assertThrows(ValidationException.class, () -> service.create(2L, input));
        verify(debtRepository, never()).save(any());
    }

    @ParameterizedTest(name = "CA-06 actualización: {0}")
    @MethodSource("invalidChanges")
    @DisplayName("CA-06: actualización inválida no modifica la deuda persistida")
    void shouldRejectInvalidUpdateWithoutMutation(String name, Consumer<Debt> change) {
        Debt input = validDebt();
        change.accept(input);
        when(debtRepository.findOwnedByIdForUpdate(10L, 2L)).thenReturn(Optional.of(debt));
        assertThrows(ValidationException.class, () -> service.update(2L, 10L, input));
        assertEquals("Librería", debt.getCounterparty());
        assertEquals(new BigDecimal("100000.00"), debt.getTotalAmount());
        verify(debtRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-06: rechaza deuda nula al crear o actualizar")
    void shouldRejectNullDebt() {
        assertThrows(ValidationException.class, () -> service.create(2L, null));
        when(debtRepository.findOwnedByIdForUpdate(10L, 2L)).thenReturn(Optional.of(debt));
        assertThrows(ValidationException.class, () -> service.update(2L, 10L, null));
    }

    @Test
    @DisplayName("CA-07: editar total a lo abonado cierra y aumentarlo reabre, sin cambiar dueño/id")
    void shouldRecalculateStatusWhenTotalChanges() {
        when(debtRepository.findOwnedByIdForUpdate(10L, 2L)).thenReturn(Optional.of(debt));
        when(paymentRepository.sumByDebtId(10L)).thenReturn(new BigDecimal("60000.0"));
        when(debtRepository.save(debt)).thenReturn(debt);
        Debt changes = validDebt();
        changes.setTotalAmount(new BigDecimal("60000.00"));
        changes.setAccessAccount(AccessAccount.builder().id(99L).build());
        changes.setId(99L);
        changes.setStatus('P');
        assertEquals('C', service.update(2L, 10L, changes).getStatus());

        changes.setTotalAmount(new BigDecimal("80000.00"));
        assertEquals('P', service.update(2L, 10L, changes).getStatus());
        assertEquals(10L, debt.getId());
        assertSame(owner, debt.getAccessAccount());
    }

    @Test
    @DisplayName("CA-07: rechaza total menor que lo abonado sin modificar campos")
    void shouldRejectTotalBelowPaidAmount() {
        when(debtRepository.findOwnedByIdForUpdate(10L, 2L)).thenReturn(Optional.of(debt));
        when(paymentRepository.sumByDebtId(10L)).thenReturn(new BigDecimal("60000.00"));
        Debt changes = validDebt();
        changes.setTotalAmount(new BigDecimal("59999.99"));
        changes.setCounterparty("Otro nombre");
        assertThrows(ValidationException.class, () -> service.update(2L, 10L, changes));
        assertEquals("Librería", debt.getCounterparty());
        assertEquals(new BigDecimal("100000.00"), debt.getTotalAmount());
        verify(debtRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-23: nuevo origen no puede dejar pagos antes del origen")
    void shouldRejectOriginAfterExistingPayment() {
        when(debtRepository.findOwnedByIdForUpdate(10L, 2L)).thenReturn(Optional.of(debt));
        Debt changes = validDebt();
        changes.setOriginDate(LocalDate.of(2026, 11, 3));
        when(paymentRepository.existsByDebtIdAndDateBefore(10L, changes.getOriginDate())).thenReturn(true);
        assertThrows(ValidationException.class, () -> service.update(2L, 10L, changes));
        assertEquals(LocalDate.of(2026, 11, 1), debt.getOriginDate());
        verify(debtRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-08: elimina una deuda propia sin abonos")
    void shouldDeleteDebtWithoutPayments() {
        when(debtRepository.findOwnedByIdForUpdate(10L, 2L)).thenReturn(Optional.of(debt));
        service.delete(2L, 10L);
        verify(debtRepository).delete(debt);
    }

    @Test
    @DisplayName("CA-08: rechaza borrado si la deuda tiene abonos")
    void shouldPreserveDebtWithPayments() {
        when(debtRepository.findOwnedByIdForUpdate(10L, 2L)).thenReturn(Optional.of(debt));
        when(paymentRepository.existsByDebtId(10L)).thenReturn(true);
        assertThrows(ConflictException.class, () -> service.delete(2L, 10L));
        verify(debtRepository, never()).delete(any());
    }

    @Test
    @DisplayName("CA-09: no actualiza ni elimina deudas ajenas o inexistentes")
    void shouldRejectUnknownDebtWrites() {
        assertThrows(EntityNotFoundException.class, () -> service.update(2L, 99L, validDebt()));
        assertThrows(EntityNotFoundException.class, () -> service.delete(2L, 99L));
        verifyNoInteractions(paymentRepository);
    }

    @Test
    @DisplayName("CA-03: saldo usa el agregado y no la colección de pagos")
    void shouldCalculateBalanceFromAggregate() {
        DebtBalanceView view = balanceView(new BigDecimal("50000.00"));
        when(debtRepository.findBalanceByIdAndAccessAccountId(10L, 2L))
                .thenReturn(Optional.of(view));
        DebtBalance balance = service.getBalance(2L, 10L);
        assertEquals(10L, balance.debtId());
        assertEquals(0, new BigDecimal("50000.00").compareTo(balance.paidAmount()));
        assertEquals(0, new BigDecimal("50000.00").compareTo(balance.pendingAmount()));
        assertEquals('P', balance.status());
        verifyNoInteractions(paymentRepository);
    }

    @Test
    @DisplayName("CA-03: saldo sin abonos conserva todo el total como pendiente")
    void shouldCalculateUnpaidBalance() {
        DebtBalanceView view = balanceView(BigDecimal.ZERO);
        when(debtRepository.findBalanceByIdAndAccessAccountId(10L, 2L))
                .thenReturn(Optional.of(view));
        assertEquals(0, new BigDecimal("100000.00").compareTo(service.getBalance(2L, 10L).pendingAmount()));
    }

    @Test
    @DisplayName("RN-01: rechaza ids nulos o no positivos antes de consultar")
    void shouldValidateIdentifiers() {
        assertThrows(ValidationException.class, () -> service.findAll(null));
        assertThrows(ValidationException.class, () -> service.findAll(0L));
        assertThrows(ValidationException.class, () -> service.findById(2L, null));
        assertThrows(ValidationException.class, () -> service.findById(2L, -1L));
        assertThrows(ValidationException.class, () -> service.create(null, validDebt()));
        assertThrows(ValidationException.class, () -> service.update(null, 10L, validDebt()));
        assertThrows(ValidationException.class, () -> service.delete(2L, null));
        assertThrows(ValidationException.class, () -> service.getBalance(null, 10L));
        verifyNoInteractions(debtRepository, paymentRepository, accountRepository);
    }

    static Stream<Arguments> invalidChanges() {
        return Stream.of(
                invalid("contraparte nula", d -> d.setCounterparty(null)),
                invalid("contraparte vacía", d -> d.setCounterparty("  ")),
                invalid("contraparte demasiado larga", d -> d.setCounterparty("x".repeat(151))),
                invalid("tipo nulo", d -> d.setType(null)),
                invalid("tipo desconocido", d -> d.setType('X')),
                invalid("monto nulo", d -> d.setTotalAmount(null)),
                invalid("monto cero", d -> d.setTotalAmount(BigDecimal.ZERO)),
                invalid("monto negativo", d -> d.setTotalAmount(BigDecimal.ONE.negate())),
                invalid("más de dos decimales", d -> d.setTotalAmount(new BigDecimal("1.001"))),
                invalid("más de doce enteros", d -> d.setTotalAmount(new BigDecimal("1000000000000.00"))),
                invalid("notación exponencial fuera de rango", d -> d.setTotalAmount(new BigDecimal("1E+12"))),
                invalid("origen nulo", d -> d.setOriginDate(null)),
                invalid("vencimiento nulo", d -> d.setDueDate(null)),
                invalid("vencimiento anterior al origen", d -> d.setDueDate(LocalDate.of(2026, 10, 31))),
                invalid("descripción demasiado larga", d -> d.setDescription("x".repeat(256))));
    }

    private static Arguments invalid(String name, Consumer<Debt> change) {
        return Arguments.of(name, change);
    }

    private Debt validDebt() {
        return Debt.builder().counterparty("Librería").type('D').totalAmount(new BigDecimal("100000.00"))
                .originDate(LocalDate.of(2026, 11, 1)).dueDate(LocalDate.of(2026, 12, 1)).status('P').build();
    }

    private DebtBalanceView balanceView(BigDecimal paid) {
        DebtBalanceView view = mock(DebtBalanceView.class);
        when(view.getDebtId()).thenReturn(debt.getId());
        when(view.getTotalAmount()).thenReturn(debt.getTotalAmount());
        when(view.getPaidAmount()).thenReturn(paid);
        when(view.getPendingAmount()).thenReturn(debt.getTotalAmount().subtract(paid));
        when(view.getStatus()).thenReturn(debt.getStatus());
        return view;
    }
    @Test
    @DisplayName("CA-06 / CA-07: a las 22:00 de Bogotá el resumen separa vencidas y próximas con D como corte (no el día de UTC)")
    void summaryCutsOverdueAtBusinessToday() {
        DebtSummaryTotals totals = mock(DebtSummaryTotals.class);
        when(totals.getTotalOwed()).thenReturn(new BigDecimal("90"));
        when(totals.getTotalReceivable()).thenReturn(new BigDecimal("80"));
        List<UpcomingDebtView> pending = List.of(upcoming(1L, LocalDate.of(2026, 3, 13)),
                upcoming(2L, LocalDate.of(2026, 3, 14)), upcoming(3L, LocalDate.of(2026, 4, 13)));
        when(debtRepository.findSummaryTotals(2L)).thenReturn(Optional.of(totals));
        when(debtRepository.findPendingDueUntil(2L, LocalDate.of(2026, 4, 13))).thenReturn(pending);

        DebtSummary result = service.getSummary(2L);

        assertEquals(List.of(1L), result.overdueDebts().stream().map(d -> d.debtId()).toList());
        assertEquals(List.of(2L, 3L), result.upcomingDebts().stream().map(d -> d.debtId()).toList());
    }

    private UpcomingDebtView upcoming(Long id, LocalDate dueDate) {
        UpcomingDebtView view = mock(UpcomingDebtView.class);
        when(view.getDebtId()).thenReturn(id);
        when(view.getCounterparty()).thenReturn("Contraparte");
        when(view.getType()).thenReturn('D');
        when(view.getDueDate()).thenReturn(dueDate);
        when(view.getPendingAmount()).thenReturn(new BigDecimal("10.00"));
        return view;
    }

    @Test
    @DisplayName("RF22 CA-03: resumen valida actor y cuenta inexistente")
    void summaryRejectsInvalidOrUnknownAccount() {
        assertThrows(ValidationException.class, () -> service.getSummary(null));
        assertThrows(ValidationException.class, () -> service.getSummary(0L));
        when(debtRepository.findSummaryTotals(99L)).thenReturn(Optional.empty());
        assertThrows(EntityNotFoundException.class, () -> service.getSummary(99L));
    }

    @Test
    @DisplayName("CA-09 / RN-10: un id de cuenta o de deuda nulo, cero o negativo es un 400 con el mensaje unificado")
    void shouldRejectNonPositiveIdsWithUnifiedMessage() {
        String message = "El identificador debe ser un número positivo.";
        for (Long invalid : new Long[]{null, 0L, -1L}) {
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findAll(invalid)).getMessage());
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findById(invalid, 10L)).getMessage());
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findById(2L, invalid)).getMessage());
        }
        verifyNoInteractions(debtRepository);
    }
}
