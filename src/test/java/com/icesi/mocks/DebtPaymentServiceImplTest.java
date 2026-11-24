package com.icesi.mocks;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Debt;
import com.icesi.model.DebtPayment;
import com.icesi.repository.IDebtPaymentRepository;
import com.icesi.repository.IDebtRepository;
import com.icesi.service.impl.DebtPaymentServiceImpl;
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
@DisplayName("Servicio de abonos: sobrepagos, cierre y reapertura")
class DebtPaymentServiceImplTest {

    /** 03:00Z = 22:00 del 14 de marzo de 2026 en Bogotá: UTC ya está en el día siguiente. */
    private static final BusinessClock CLOCK = new BusinessClock(Clock.fixed(Instant.parse("2026-03-15T03:00:00Z"), ZoneOffset.UTC));
    @Mock private IDebtRepository debtRepository;
    @Mock private IDebtPaymentRepository paymentRepository;
    @Spy private BusinessClock clock = CLOCK;
    @InjectMocks private DebtPaymentServiceImpl service;
    private Debt debt;
    private DebtPayment payment;

    @BeforeEach
    void setUp() {
        debt = Debt.builder().id(10L).totalAmount(new BigDecimal("100000.00"))
                .originDate(today().minusDays(10)).status('P').build();
        payment = DebtPayment.builder().id(20L).debt(debt).amount(new BigDecimal("40000.00"))
                .date(today().minusDays(1)).build();
    }

    @Test
    @DisplayName("CA-16: lista pagos solo después de comprobar la propiedad de la deuda")
    void shouldListOwnedPayments() {
        when(debtRepository.findByIdAndAccessAccountId(10L, 2L)).thenReturn(Optional.of(debt));
        when(paymentRepository.findByDebtIdAndDebtAccessAccountId(10L, 2L)).thenReturn(List.of(payment));
        assertEquals(List.of(payment), service.findAll(2L, 10L));
    }

    @Test
    @DisplayName("CA-16: deuda propia sin abonos devuelve una lista vacía")
    void shouldReturnEmptyPaymentList() {
        when(debtRepository.findByIdAndAccessAccountId(10L, 2L)).thenReturn(Optional.of(debt));
        assertTrue(service.findAll(2L, 10L).isEmpty());
    }

    @Test
    @DisplayName("CA-14: consulta un abono por id, padre y propietario")
    void shouldFindOwnedPayment() {
        when(debtRepository.findByIdAndAccessAccountId(10L, 2L)).thenReturn(Optional.of(debt));
        when(paymentRepository.findByIdAndDebtIdAndDebtAccessAccountId(20L, 10L, 2L))
                .thenReturn(Optional.of(payment));
        assertSame(payment, service.findById(2L, 10L, 20L));
    }

    @Test
    @DisplayName("CA-04: no devuelve una lista vacía para ocultar una deuda ajena inexistente")
    void shouldRejectUnknownParentOnReads() {
        assertThrows(EntityNotFoundException.class, () -> service.findAll(2L, 99L));
        assertThrows(EntityNotFoundException.class, () -> service.findById(2L, 99L, 20L));
        verifyNoInteractions(paymentRepository);
    }

    @Test
    @DisplayName("CA-14: rechaza pago inexistente o bajo otra deuda")
    void shouldRejectUnknownPayment() {
        when(debtRepository.findByIdAndAccessAccountId(10L, 2L)).thenReturn(Optional.of(debt));
        assertThrows(EntityNotFoundException.class, () -> service.findById(2L, 10L, 99L));
    }

    @Test
    @DisplayName("CA-10: abono parcial conserva deuda pendiente e ignora id y padre del body")
    void shouldCreatePartialPayment() {
        lockDebt();
        when(paymentRepository.sumByDebtId(10L)).thenReturn(BigDecimal.ZERO);
        when(paymentRepository.save(any(DebtPayment.class))).thenAnswer(i -> i.getArgument(0));
        DebtPayment input = validPayment("40000");
        input.setId(99L);
        input.setDebt(Debt.builder().id(99L).build());
        DebtPayment result = service.create(2L, 10L, input);
        assertNull(result.getId());
        assertSame(debt, result.getDebt());
        assertEquals(new BigDecimal("40000.00"), result.getAmount());
        assertEquals('P', debt.getStatus());
        verify(debtRepository).save(debt);
    }

    @Test
    @DisplayName("CA-03 / CA-07: a las 22:00 de Bogotá (UTC ya en D+1) un abono fechado D+1 se rechaza")
    void shouldRejectTomorrowAtTenPmBogota() {
        lockDebt();
        DebtPayment tomorrow = validPayment("40000");
        tomorrow.setDate(LocalDate.of(2026, 3, 15));

        assertThrows(ValidationException.class, () -> service.create(2L, 10L, tomorrow));
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-03 / CA-07: a las 22:00 de Bogotá (UTC ya en D+1) un abono fechado D se acepta")
    void shouldAcceptTodayAtTenPmBogota() {
        lockDebt();
        when(paymentRepository.sumByDebtId(10L)).thenReturn(BigDecimal.ZERO);
        when(paymentRepository.save(any(DebtPayment.class))).thenAnswer(i -> i.getArgument(0));
        DebtPayment today = validPayment("40000");
        today.setDate(LocalDate.of(2026, 3, 14));

        DebtPayment result = service.create(2L, 10L, today);

        assertEquals(LocalDate.of(2026, 3, 14), result.getDate());
    }

    @Test
    @DisplayName("CA-11: un abono exacto cierra aunque las escalas BigDecimal difieran")
    void shouldCloseDebtOnExactPayment() {
        lockDebt();
        when(paymentRepository.sumByDebtId(10L)).thenReturn(new BigDecimal("40000.0"));
        when(paymentRepository.save(any(DebtPayment.class))).thenAnswer(i -> i.getArgument(0));
        service.create(2L, 10L, validPayment("60000.00"));
        assertEquals('C', debt.getStatus());
    }

    @Test
    @DisplayName("CA-12: rechaza sobrepago y no cambia ni pago ni estado")
    void shouldRejectOverpayment() {
        lockDebt();
        when(paymentRepository.sumByDebtId(10L)).thenReturn(new BigDecimal("40000.00"));
        assertThrows(ValidationException.class, () -> service.create(2L, 10L, validPayment("60000.01")));
        verify(paymentRepository, never()).save(any());
        verify(debtRepository, never()).save(any());
        assertEquals('P', debt.getStatus());
    }

    @Test
    @DisplayName("CA-12: no se puede registrar otro abono en una deuda ya saldada")
    void shouldRejectPaymentAfterDebtIsSettled() {
        lockDebt();
        debt.setStatus('C');
        when(paymentRepository.sumByDebtId(10L)).thenReturn(new BigDecimal("100000.00"));
        assertThrows(ValidationException.class, () -> service.create(2L, 10L, validPayment("0.01")));
        assertEquals('C', debt.getStatus());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-22: admite abonos en origen y hoy, límites incluidos")
    void shouldAllowInclusivePaymentDateBoundaries() {
        lockDebt();
        when(paymentRepository.sumByDebtId(10L)).thenReturn(BigDecimal.ZERO);
        when(paymentRepository.save(any(DebtPayment.class))).thenAnswer(i -> i.getArgument(0));
        DebtPayment input = validPayment("1.00");
        input.setDate(debt.getOriginDate());
        assertEquals(debt.getOriginDate(), service.create(2L, 10L, input).getDate());
        input.setDate(today());
        assertEquals(today(), service.create(2L, 10L, input).getDate());
    }

    @ParameterizedTest(name = "CA-13/22: {0}")
    @MethodSource("invalidChanges")
    @DisplayName("CA-13/22: rechaza pagos inválidos antes de guardar")
    void shouldRejectInvalidCreation(String name, Consumer<DebtPayment> change) {
        lockDebt();
        DebtPayment input = validPayment("40000.00");
        change.accept(input);
        assertThrows(ValidationException.class, () -> service.create(2L, 10L, input));
        verify(paymentRepository, never()).save(any());
        verify(debtRepository, never()).save(any());
    }

    @ParameterizedTest(name = "CA-13/22 actualización: {0}")
    @MethodSource("invalidChanges")
    @DisplayName("CA-13/22: actualización inválida conserva el abono original")
    void shouldRejectInvalidUpdate(String name, Consumer<DebtPayment> change) {
        lockDebt();
        when(paymentRepository.findByIdAndDebtIdAndDebtAccessAccountId(20L, 10L, 2L))
                .thenReturn(Optional.of(payment));
        DebtPayment input = validPayment("40000.00");
        change.accept(input);
        assertThrows(ValidationException.class, () -> service.update(2L, 10L, 20L, input));
        assertEquals(new BigDecimal("40000.00"), payment.getAmount());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-13: rechaza el pago nulo")
    void shouldRejectNullPayment() {
        lockDebt();
        assertThrows(ValidationException.class, () -> service.create(2L, 10L, null));
        when(paymentRepository.findByIdAndDebtIdAndDebtAccessAccountId(20L, 10L, 2L))
                .thenReturn(Optional.of(payment));
        assertThrows(ValidationException.class, () -> service.update(2L, 10L, 20L, null));
    }

    @Test
    @DisplayName("CA-17: reducir un abono de una deuda cerrada la reabre sin cambiar su id o padre")
    void shouldReopenDebtWhenReducingPayment() {
        lockDebt();
        debt.setStatus('C');
        payment.setAmount(new BigDecimal("100000.00"));
        when(paymentRepository.findByIdAndDebtIdAndDebtAccessAccountId(20L, 10L, 2L))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.sumByDebtId(10L)).thenReturn(new BigDecimal("100000.00"));
        when(paymentRepository.save(payment)).thenReturn(payment);
        DebtPayment changes = validPayment("80000.00");
        changes.setId(99L);
        changes.setDebt(Debt.builder().id(99L).build());
        DebtPayment result = service.update(2L, 10L, 20L, changes);
        assertSame(payment, result);
        assertEquals(20L, result.getId());
        assertSame(debt, result.getDebt());
        assertEquals(new BigDecimal("80000.00"), result.getAmount());
        assertEquals('P', debt.getStatus());
    }

    @Test
    @DisplayName("CA-17: aumentar un abono al pendiente exacto cierra descontando su valor anterior")
    void shouldReplaceRatherThanAddExistingPayment() {
        lockDebt();
        when(paymentRepository.findByIdAndDebtIdAndDebtAccessAccountId(20L, 10L, 2L))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.sumByDebtId(10L)).thenReturn(new BigDecimal("70000.00"));
        when(paymentRepository.save(payment)).thenReturn(payment);
        service.update(2L, 10L, 20L, validPayment("70000.00"));
        assertEquals('C', debt.getStatus());
    }

    @Test
    @DisplayName("CA-12: corregir un pago no permite superar el total")
    void shouldRejectOverpaymentOnUpdate() {
        lockDebt();
        when(paymentRepository.findByIdAndDebtIdAndDebtAccessAccountId(20L, 10L, 2L))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.sumByDebtId(10L)).thenReturn(new BigDecimal("70000.00"));
        assertThrows(ValidationException.class, () -> service.update(2L, 10L, 20L, validPayment("70000.01")));
        assertEquals(new BigDecimal("40000.00"), payment.getAmount());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-17: borrar un abono vacía su escritura antes de sumar y reabre la deuda")
    void shouldFlushDeletionBeforeRecalculatingDebt() {
        lockDebt();
        debt.setStatus('C');
        when(paymentRepository.findByIdAndDebtIdAndDebtAccessAccountId(20L, 10L, 2L))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.sumByDebtId(10L)).thenReturn(BigDecimal.ZERO);
        service.delete(2L, 10L, 20L);
        var order = inOrder(paymentRepository, debtRepository);
        order.verify(paymentRepository).delete(payment);
        order.verify(paymentRepository).flush();
        order.verify(paymentRepository).sumByDebtId(10L);
        order.verify(debtRepository).save(debt);
        assertEquals('P', debt.getStatus());
    }

    @Test
    @DisplayName("CA-04: escrituras sobre una deuda ajena no acceden a pagos")
    void shouldRejectUnknownParentOnWrites() {
        assertThrows(EntityNotFoundException.class, () -> service.create(2L, 99L, validPayment("1.00")));
        assertThrows(EntityNotFoundException.class, () -> service.update(2L, 99L, 20L, validPayment("1.00")));
        assertThrows(EntityNotFoundException.class, () -> service.delete(2L, 99L, 20L));
        verifyNoInteractions(paymentRepository);
    }

    @Test
    @DisplayName("CA-14: no corrige ni elimina un abono bajo padre incorrecto")
    void shouldRejectUnknownPaymentWrites() {
        lockDebt();
        assertThrows(EntityNotFoundException.class, () -> service.update(2L, 10L, 99L, validPayment("1.00")));
        assertThrows(EntityNotFoundException.class, () -> service.delete(2L, 10L, 99L));
        verify(paymentRepository, never()).save(any());
        verify(paymentRepository, never()).delete(any());
    }

    @Test
    @DisplayName("RN-01: ids inválidos se rechazan antes de consultar repositorios")
    void shouldValidateIdentifiers() {
        assertThrows(ValidationException.class, () -> service.findAll(null, 10L));
        assertThrows(ValidationException.class, () -> service.findAll(2L, 0L));
        assertThrows(ValidationException.class, () -> service.findById(2L, 10L, null));
        assertThrows(ValidationException.class, () -> service.create(0L, 10L, validPayment("1.00")));
        assertThrows(ValidationException.class, () -> service.update(2L, 10L, -1L, validPayment("1.00")));
        assertThrows(ValidationException.class, () -> service.delete(2L, null, 20L));
        verifyNoInteractions(debtRepository, paymentRepository);
    }

    static Stream<Arguments> invalidChanges() {
        return Stream.of(
                invalid("monto nulo", p -> p.setAmount(null)),
                invalid("monto cero", p -> p.setAmount(BigDecimal.ZERO)),
                invalid("monto negativo", p -> p.setAmount(BigDecimal.ONE.negate())),
                invalid("más de dos decimales", p -> p.setAmount(new BigDecimal("1.001"))),
                invalid("más de doce enteros", p -> p.setAmount(new BigDecimal("1000000000000.00"))),
                invalid("fecha nula", p -> p.setDate(null)),
                invalid("fecha anterior al origen", p -> p.setDate(today().minusDays(11))),
                invalid("fecha futura", p -> p.setDate(today().plusDays(1))));
    }

    private static Arguments invalid(String name, Consumer<DebtPayment> change) {
        return Arguments.of(name, change);
    }

    private void lockDebt() {
        when(debtRepository.findOwnedByIdForUpdate(10L, 2L)).thenReturn(Optional.of(debt));
    }

    private DebtPayment validPayment(String amount) {
        return DebtPayment.builder().amount(new BigDecimal(amount)).date(today()).build();
    }

    private static LocalDate today() {
        return CLOCK.today();
    }

    @Test
    @DisplayName("CA-09 / RN-10: un id de cuenta o de deuda nulo, cero o negativo es un 400 con el mensaje unificado")
    void shouldRejectNonPositiveIdsWithUnifiedMessage() {
        String message = "El identificador debe ser un número positivo.";
        for (Long invalid : new Long[]{null, 0L, -1L}) {
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findAll(invalid, 10L)).getMessage());
            assertEquals(message, assertThrows(ValidationException.class, () -> service.findAll(2L, invalid)).getMessage());
        }
        verifyNoInteractions(debtRepository, paymentRepository);
    }
}
