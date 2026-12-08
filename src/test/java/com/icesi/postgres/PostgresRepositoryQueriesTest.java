package com.icesi.postgres;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ejecuta en PostgreSQL cada método declarado en los repositorios, para detectar SQL que H2 acepta y PostgreSQL no.
 * Se recorren por reflexión: una consulta nueva queda cubierta sin tocar esta clase.
 */
@DisplayName("PostgreSQL: consultas propias de los repositorios")
class PostgresRepositoryQueriesTest extends PostgresTestBase {

    @Autowired
    private ApplicationContext context;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        register(registry, "queries_test");
    }

    @TestFactory
    @DisplayName("CA-32: cada consulta se ejecuta sin error")
    List<DynamicTest> everyDeclaredQueryRuns() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        List<DynamicTest> tests = new ArrayList<>();
        for (Object repository : context.getBeansOfType(JpaRepository.class).values()) {
            for (Class<?> type : repository.getClass().getInterfaces()) {
                if (!type.getPackageName().equals("com.icesi.repository")) {
                    continue;
                }
                Arrays.stream(type.getDeclaredMethods())
                        .filter(method -> !method.isDefault() && !method.isSynthetic())
                        .sorted(Comparator.comparing(Method::toString))
                        .forEach(method -> tests.add(DynamicTest.dynamicTest(
                                type.getSimpleName() + "." + method.getName() + "/" + method.getParameterCount(),
                                () -> transaction.executeWithoutResult(status -> {
                                    status.setRollbackOnly();
                                    invoke(repository, method);
                                }))));
            }
        }
        assertTrue(tests.size() >= 60, "solo se encontraron " + tests.size() + " consultas");
        return tests;
    }

    private static void invoke(Object repository, Method method) {
        Object[] arguments = Arrays.stream(method.getParameterTypes())
                .map(PostgresRepositoryQueriesTest::sample)
                .toArray();
        try {
            method.invoke(repository, arguments);
        } catch (InvocationTargetException e) {
            throw new AssertionError(method.getName() + " falló: " + e.getCause(), e.getCause());
        } catch (IllegalAccessException e) {
            throw new AssertionError(e);
        }
    }

    private static Object sample(Class<?> type) {
        if (type == Long.class || type == long.class) return 1L;
        if (type == Integer.class || type == int.class) return 1;
        if (type == Character.class || type == char.class) return 'A';
        if (type == String.class) return "x";
        if (type == LocalDate.class) return LocalDate.of(2026, 1, 15);
        if (Collection.class.isAssignableFrom(type)) return List.of(1L);
        if (type == Pageable.class) return PageRequest.of(0, 5);
        if (type == Sort.class) return Sort.by("id");
        if (type == Specification.class) return (Specification<Object>) (root, query, builder) -> builder.conjunction();
        throw new AssertionError("Falta un valor de muestra para el tipo " + type.getName());
    }
}
