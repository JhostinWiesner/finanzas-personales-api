package com.icesi.util;

import com.icesi.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("EmailPolicy")
class EmailPolicyTest {

    @ParameterizedTest
    @ValueSource(strings = {"ana@gmail.com", "ana.diaz+x@empresa.com.co", "  ANA@Example.ORG  ", "estudiante@u.icesi.edu.co"})
    @DisplayName("CA-01 / RN-01: acepta un correo con formato válido de cualquier dominio")
    void acceptsAnyDomain(String email) {
        assertDoesNotThrow(() -> EmailPolicy.requireValid(email));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ana@", "ana.gmail.com", "@gmail.com", "ana diaz@gmail.com", "ana@@gmail.com"})
    @DisplayName("CA-02: rechaza un correo sin formato válido")
    void rejectsInvalidFormat(String email) {
        ValidationException ex = assertThrows(ValidationException.class, () -> EmailPolicy.requireValid(email));
        assertEquals("El correo no tiene un formato válido.", ex.getMessage());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("CA-02: rechaza un correo ausente o en blanco")
    void rejectsBlank(String email) {
        ValidationException ex = assertThrows(ValidationException.class, () -> EmailPolicy.requireValid(email));
        assertEquals("El correo electronico es obligatorio.", ex.getMessage());
    }

    @Test
    @DisplayName("RN-01: rechaza un correo de más de 150 caracteres")
    void rejectsTooLong() {
        String email = "a".repeat(64) + "@" + ("b".repeat(50) + ".").repeat(2) + "com.co";
        assertTrue(email.length() > 150);

        ValidationException ex = assertThrows(ValidationException.class, () -> EmailPolicy.requireValid(email));
        assertEquals("El correo no puede superar 150 caracteres.", ex.getMessage());
    }
}
