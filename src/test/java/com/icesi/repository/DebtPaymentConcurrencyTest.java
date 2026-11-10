package com.icesi.repository;

import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Debt;
import com.icesi.model.DebtPayment;
import com.icesi.service.IDebtPaymentService;
import com.icesi.service.IDebtService;
import com.icesi.service.result.DebtBalance;
import com.icesi.util.BusinessClock;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:debt-payment-concurrency;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.sql.init.mode=never",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@DisplayName("Abonos: concurrencia y atomicidad con transacciones reales en H2")
class DebtPaymentConcurrencyTest {

    @Autowired private IDebtPaymentService paymentService;
    @MockitoSpyBean private IDebtRepository debtRepository;
    @Autowired private IDebtService debtService;
    @Autowired private EntityManager entityManager;
    @Autowired private IDebtPaymentRepository paymentRepository;
    @Autowired private IAccessAccountRepository accountRepository;
    @Autowired private PlatformTransactionManager transactionManager;
    private TransactionTemplate transaction;
    private Long ownerId;
    private Long debtId;

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            AccessAccount owner = accountRepository.save(AccessAccount.builder()
                    .email(UUID.randomUUID() + "@icesi.edu.co").passwordHash("test-hash")
                    .fullName("Usuario concurrente").status('A').registrationDate(today()).build());
            ownerId = owner.getId();
            Debt debt = debtRepository.save(Debt.builder().accessAccount(owner).counterparty("Librería")
                    .type('D').totalAmount(new BigDecimal("60000.00"))
                    .originDate(today().minusDays(5)).dueDate(today().plusDays(10)).status('P').build());
            debtId = debt.getId();
        });
    }

    @Test
    @DisplayName("CA-15: dos pagos concurrentes no pueden superar el pendiente")
    void shouldSerializeCompetingPayments() throws Exception {
        CountDownLatch firstPaymentWritten = new CountDownLatch(1);
        CountDownLatch releaseFirstTransaction = new CountDownLatch(1);
        CountDownLatch secondStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> transaction.executeWithoutResult(status -> {
                paymentService.create(ownerId, debtId, payment("40000.00"));
                firstPaymentWritten.countDown();
                await(releaseFirstTransaction);
            }));
            assertTrue(firstPaymentWritten.await(10, TimeUnit.SECONDS), "El primer pago debe tomar el bloqueo.");

            var second = executor.submit(() -> {
                secondStarted.countDown();
                try {
                    paymentService.create(ownerId, debtId, payment("40000.00"));
                    return true;
                } catch (ValidationException expected) {
                    return false;
                }
            });
            assertTrue(secondStarted.await(10, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class, () -> second.get(200, TimeUnit.MILLISECONDS),
                    "El segundo pago debe esperar a que termine la primera transacción.");
            releaseFirstTransaction.countDown();
            first.get(10, TimeUnit.SECONDS);
            assertFalse(second.get(10, TimeUnit.SECONDS), "Tras esperar debe rechazar el sobrepago.");

            assertEquals(0, new BigDecimal("40000.00").compareTo(paymentRepository.sumByDebtId(debtId)));
            assertEquals(1, paymentRepository.findByDebtIdAndDebtAccessAccountId(debtId, ownerId).size());
            assertEquals('P', debtRepository.findById(debtId).orElseThrow().getStatus());
        } finally {
            releaseFirstTransaction.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(15, TimeUnit.SECONDS), "No deben quedar hilos de prueba activos.");
        }
    }

    @Test
    @DisplayName("RN-07: un rollback revierte tanto el abono como el estado de la deuda")
    void shouldRollbackPaymentAndStatusTogether() {
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            paymentService.create(ownerId, debtId, payment("60000.00"));
            throw new IllegalStateException("Fallo simulado antes del commit");
        }));
        assertEquals(0, BigDecimal.ZERO.compareTo(paymentRepository.sumByDebtId(debtId)));
        assertFalse(paymentRepository.existsByDebtId(debtId));
        assertEquals('P', debtRepository.findById(debtId).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("CA-11/17: crea, cierra, corrige, reabre y elimina con datos persistidos")
    void shouldPersistClosingAndReopeningThroughPaymentLifecycle() {
        DebtPayment created = paymentService.create(ownerId, debtId, payment("60000.00"));
        assertEquals('C', debtRepository.findById(debtId).orElseThrow().getStatus());

        paymentService.update(ownerId, debtId, created.getId(), payment("50000.00"));
        assertEquals('P', debtRepository.findById(debtId).orElseThrow().getStatus());
        assertEquals(0, new BigDecimal("50000.00").compareTo(paymentRepository.sumByDebtId(debtId)));

        paymentService.delete(ownerId, debtId, created.getId());
        assertFalse(paymentRepository.existsByDebtId(debtId));
        assertEquals(0, BigDecimal.ZERO.compareTo(paymentRepository.sumByDebtId(debtId)));
        assertEquals('P', debtRepository.findById(debtId).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("CA-03/RN-07: el saldo no mezcla estado previo con pagos confirmados después")
    void shouldReadBalanceAsOneConsistentSnapshot() throws Exception {
        CountDownLatch snapshotRead = new CountDownLatch(1);
        CountDownLatch paymentCommitted = new CountDownLatch(1);
        // Coordinate the old two-query path after reading the entity, before summing payments.
        // A single-query balance implementation does not use this entity lookup and already has its snapshot.
        doAnswer(invocation -> {
            Debt snapshot = entityManager.find(Debt.class, debtId);
            snapshotRead.countDown();
            await(paymentCommitted);
            return Optional.of(snapshot);
        }).when(debtRepository).findByIdAndAccessAccountId(debtId, ownerId);

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            var reader = executor.submit(() -> {
                DebtBalance balance = debtService.getBalance(ownerId, debtId);
                snapshotRead.countDown();
                return balance;
            });
            assertTrue(snapshotRead.await(10, TimeUnit.SECONDS));
            paymentService.create(ownerId, debtId, payment("60000.00"));
            paymentCommitted.countDown();
            DebtBalance snapshot = reader.get(10, TimeUnit.SECONDS);
            assertTrue(snapshot.pendingAmount().signum() >= 0);
            assertEquals(snapshot.pendingAmount().signum() == 0 ? 'C' : 'P', snapshot.status(),
                    "El estado y el pendiente deben representar la misma instantánea.");
            assertEquals(0, snapshot.totalAmount().subtract(snapshot.paidAmount()).compareTo(snapshot.pendingAmount()));
        } finally {
            paymentCommitted.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(15, TimeUnit.SECONDS));
        }
    }

    @Test
    @DisplayName("RF22 CA-04: pago entre totales y listas no mezcla instantáneas del resumen")
    void summarySnapshot() throws Exception {
        var read = new CountDownLatch(1);
        var committed = new CountDownLatch(1);
        doAnswer(invocation -> {
            var amount = entityManager.find(Debt.class, debtId).getTotalAmount();
            var pending = amount.subtract(paymentRepository.sumByDebtId(debtId));
            read.countDown();
            await(committed);
            return Optional.of(new com.icesi.repository.projection.DebtSummaryTotals() {
                public BigDecimal getTotalOwed() { return pending; }
                public BigDecimal getTotalReceivable() { return BigDecimal.ZERO; }
            });
        }).when(debtRepository).findSummaryTotals(ownerId);
        var executor = Executors.newSingleThreadExecutor();
        try {
            var reader = executor.submit(() -> debtService.getSummary(ownerId));
            assertTrue(read.await(10, TimeUnit.SECONDS));
            paymentService.create(ownerId, debtId, payment("60000.00"));
            committed.countDown();
            var result = reader.get(15, TimeUnit.SECONDS);
            assertEquals(0, new BigDecimal("60000").compareTo(result.totalOwed()));
            assertEquals(1, result.upcomingDebts().size());
            assertEquals(0, result.totalOwed().compareTo(result.upcomingDebts().get(0).pendingAmount()));
        } finally {
            committed.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(15, TimeUnit.SECONDS));
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(15, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Tiempo de espera agotado en la transacción de prueba.");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Transacción de prueba interrumpida.", exception);
        }
    }

    private static DebtPayment payment(String amount) {
        return DebtPayment.builder().amount(new BigDecimal(amount)).date(today()).build();
    }

    private static LocalDate today() {
        return LocalDate.now(BusinessClock.ZONE);
    }
}
