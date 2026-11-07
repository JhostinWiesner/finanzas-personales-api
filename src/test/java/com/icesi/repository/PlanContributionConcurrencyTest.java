package com.icesi.repository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

import com.icesi.exception.ValidationException;
import com.icesi.model.*;
import com.icesi.service.IPlanContributionService;
import com.icesi.service.ISavingsPlanService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:plan-contribution-concurrency;DB_CLOSE_"
                              + "DELAY=-1;LOCK_TIMEOUT=10000",
                    "spring.sql.init.mode=never", "spring.jpa.hibernate.ddl-auto=create-drop",
                    "spring.jpa.show-sql=false"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@DisplayName("M6: concurrencia y atomicidad con transacciones reales H2")
class PlanContributionConcurrencyTest {
    @Autowired private ISavingsPlanService planService;
    @Autowired private IPlanContributionService contributionService;
    @Autowired private ISavingsPlanRepository plans;
    @MockitoSpyBean private IPlanParticipantRepository participants;
    @Autowired private IPlanContributionRepository contributions;
    @Autowired private IAccessAccountRepository accounts;
    @Autowired private IFinancialAccountRepository financialAccounts;
    @Autowired private IFinancialAccountTypeRepository types;
    @Autowired private PlatformTransactionManager transactionManager;
    private TransactionTemplate transaction;
    private Long ownerId;
    private Long planId;
    private Long financialAccountId;

    @BeforeEach
    void setup() {
        transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            var owner = accounts.save(AccessAccount.builder()
                    .email(UUID.randomUUID() + "@icesi.edu.co")
                    .passwordHash("test-hash")
                    .fullName("Usuario concurrente")
                    .registrationDate(today())
                    .status('A')
                    .build());
            ownerId = owner.getId();
            var type = types.save(FinancialAccountType.builder().name("Tipo " + UUID.randomUUID()).build());
            financialAccountId = financialAccounts
                                     .save(FinancialAccount.builder()
                                             .accessAccount(owner)
                                             .financialAccountType(type)
                                             .name("Ahorros")
                                             .initialBalance(new BigDecimal("1000000.00"))
                                             .status('A')
                                             .build())
                                     .getId();
            planId = planService.create(ownerId, plan()).getId();
        });
    }

    @Test
    @DisplayName("CA-24/30: aporte espera el cierre confirmado y no atraviesa el bloqueo del plan")
    void confirmedCloseBlocksContributionCreation() throws Exception {
        contributionService.create(ownerId, planId, contribution("100000.00"), financialAccountId);
        var closeWritten = new CountDownLatch(1);
        var releaseClose = new CountDownLatch(1);
        var contributionStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            var closer = executor.submit(() -> transaction.executeWithoutResult(status -> {
                planService.close(ownerId, planId);
                closeWritten.countDown();
                await(releaseClose);
            }));
            assertTrue(
                closeWritten.await(10, TimeUnit.SECONDS), "El cierre debe obtener primero el bloqueo.");
            var creator = executor.submit(() -> {
                contributionStarted.countDown();
                try {
                    contributionService.create(ownerId, planId, contribution("100.00"), financialAccountId);
                    return true;
                } catch (ValidationException expected) {
                    return false;
                }
            });
            assertTrue(contributionStarted.await(10, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class,
                ()
                    -> creator.get(200, TimeUnit.MILLISECONDS),
                "El aporte debe esperar mientras la transacción de cierre mantiene el bloqueo.");
            releaseClose.countDown();
            closer.get(10, TimeUnit.SECONDS);
            assertFalse(
                creator.get(10, TimeUnit.SECONDS), "El aporte debe rechazar el estado cerrado confirmado.");
            assertEquals('C', plans.findById(planId).orElseThrow().getStatus());
            assertEquals(1, contributions.findByPlanParticipantPlanId(planId).size());
            assertEquals(0, new BigDecimal("100000.00").compareTo(contributions.sumActiveByPlanId(planId)));
        } finally {
            releaseClose.countDown();
            stop(executor);
        }
    }

    @Test
    @DisplayName("CA-20/21/32: retiros concurrentes se serializan y conservan una única fila R")
    void concurrentWithdrawalsRemainIdempotent() throws Exception {
        Long id =
            contributionService.create(ownerId, planId, contribution("30000.00"), financialAccountId).getId();
        var firstWithdrawn = new CountDownLatch(1);
        var releaseFirst = new CountDownLatch(1);
        var secondStarted = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> transaction.executeWithoutResult(status -> {
                assertEquals('R', contributionService.withdraw(ownerId, planId, id).getStatus());
                firstWithdrawn.countDown();
                await(releaseFirst);
            }));
            assertTrue(firstWithdrawn.await(10, TimeUnit.SECONDS));
            var second = executor.submit(() -> {
                secondStarted.countDown();
                return contributionService.withdraw(ownerId, planId, id).getStatus();
            });
            assertTrue(secondStarted.await(10, TimeUnit.SECONDS));
            assertThrows(TimeoutException.class,
                () -> second.get(200, TimeUnit.MILLISECONDS), "El segundo retiro debe esperar al primero.");
            releaseFirst.countDown();
            first.get(10, TimeUnit.SECONDS);
            assertEquals('R', second.get(10, TimeUnit.SECONDS));
            assertEquals('R', contributions.findById(id).orElseThrow().getStatus());
            assertEquals(1, contributions.findByPlanParticipantPlanId(planId).size());
            assertEquals(0, contributions.sumActiveByPlanId(planId).signum());
            assertEquals(0, contributions.sumActiveContributionsByAccount(financialAccountId).signum());
        } finally {
            releaseFirst.countDown();
            stop(executor);
        }
    }

    @Test
    @DisplayName("CA-01/30: fallo al guardar membresía automática revierte la creación del plan")
    void membershipFailureRollsBackPlanCreation() {
        long planCount = plans.count();
        long participantCount = participants.count();
        doThrow(new IllegalStateException("Fallo simulado al guardar la membresía del dueño"))
            .when(participants)
            .save(any(PlanParticipant.class));
        try {
            assertThrows(IllegalStateException.class, () -> planService.create(ownerId, plan()));
        } finally {
            reset(participants);
        }
        assertEquals(
            planCount, plans.count(), "El INSERT del plan debe revertirse con el fallo de su membresía.");
        assertEquals(participantCount, participants.count());
        assertEquals(1, plans.findVisibleByAccountId(ownerId).size());
    }

    @Test
    @DisplayName("CA-20/30: rollback del retiro conserva importe, estado y saldo agregado")
    void withdrawalRollbackPreservesActiveContribution() {
        Long id =
            contributionService.create(ownerId, planId, contribution("30000.00"), financialAccountId).getId();
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            contributionService.withdraw(ownerId, planId, id);
            contributions.flush();
            throw new IllegalStateException("Fallo simulado antes del commit del retiro");
        }));
        assertEquals('A', contributions.findById(id).orElseThrow().getStatus());
        assertEquals(0,
            new BigDecimal("30000.00")
                .compareTo(contributions.sumActiveContributionsByAccount(financialAccountId)));
    }

    private static SavingsPlan plan() {
        return SavingsPlan.builder()
            .name("Meta concurrente")
            .targetAmount(new BigDecimal("100000.00"))
            .targetDate(today().plusMonths(1))
            .shared('S')
            .build();
    }
    private static PlanContribution contribution(String amount) {
        return PlanContribution.builder().amount(new BigDecimal(amount)).date(today()).build();
    }
    private static LocalDate today() {
        return LocalDate.now(ZoneId.of("America/Bogota"));
    }
    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(15, TimeUnit.SECONDS))
                throw new IllegalStateException("Tiempo de espera agotado en la transacción de prueba.");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Transacción de prueba interrumpida.", exception);
        }
    }
    private static void stop(ExecutorService executor) throws InterruptedException {
        executor.shutdownNow();
        assertTrue(
            executor.awaitTermination(15, TimeUnit.SECONDS), "No deben quedar hilos de prueba activos.");
    }
}
