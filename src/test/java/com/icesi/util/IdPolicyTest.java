package com.icesi.util;

import com.icesi.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("IdPolicy: validación de id positivo")
class IdPolicyTest {

    private static final String MESSAGE = "El identificador debe ser un número positivo.";

    @Test
    @DisplayName("CA-09 / RN-03: un id nulo se rechaza con el mensaje unificado")
    void rejectsNull() {
        ValidationException error = assertThrows(ValidationException.class, () -> IdPolicy.requirePositive(null));
        assertEquals(MESSAGE, error.getMessage());
    }

    @Test
    @DisplayName("CA-09 / RN-03: cero y los negativos se rechazan con el mensaje unificado")
    void rejectsZeroAndNegatives() {
        for (long id : new long[]{0L, -1L, Long.MIN_VALUE}) {
            ValidationException error = assertThrows(ValidationException.class, () -> IdPolicy.requirePositive(id));
            assertEquals(MESSAGE, error.getMessage(), "id " + id);
        }
    }

    @Test
    @DisplayName("CA-10: un id positivo no lanza")
    void acceptsPositive() {
        assertDoesNotThrow(() -> IdPolicy.requirePositive(1L));
        assertDoesNotThrow(() -> IdPolicy.requirePositive(Long.MAX_VALUE));
    }

    @Test
    @DisplayName("La clase de utilidad no se puede instanciar")
    void cannotBeInstantiated() throws Exception {
        Constructor<IdPolicy> constructor = IdPolicy.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        InvocationTargetException error = assertThrows(InvocationTargetException.class, constructor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, error.getCause());
    }
}
