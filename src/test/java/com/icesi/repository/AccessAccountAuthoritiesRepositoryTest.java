package com.icesi.repository;

import com.icesi.model.AccessAccount;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Carga de una cuenta con sus preferencias, roles y permisos")
class AccessAccountAuthoritiesRepositoryTest {

    @Autowired
    private IAccessAccountRepository repository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    @DisplayName("RN-06: findWithAuthoritiesById trae todo lo que usa SecurityUser en una sola consulta")
    void loadsEverythingInOneStatement() {
        Long id = repository.findByEmail("laura.perez@example.com").orElseThrow().getId();
        entityManager.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        boolean wasEnabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            AccessAccount account = repository.findWithAuthoritiesById(id).orElseThrow();

            assertTrue(Hibernate.isInitialized(account.getUserSettings()));
            assertTrue(Hibernate.isInitialized(account.getRoles()));
            account.getRoles().forEach(role -> assertTrue(Hibernate.isInitialized(role.getPermissions())));
            assertEquals(1, statistics.getPrepareStatementCount());
        } finally {
            statistics.setStatisticsEnabled(wasEnabled);
        }
    }
}
