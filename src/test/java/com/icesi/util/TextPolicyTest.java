package com.icesi.util;

import com.icesi.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("TextPolicy: textos recortados y no vacíos (RN-14)")
class TextPolicyTest {

    @Test
    @DisplayName("RN-14: devuelve el texto sin espacios al inicio ni al final")
    void trimsValue() {
        assertEquals("Libra esterlina", TextPolicy.requireTrimmed("  Libra esterlina ", "obligatorio"));
        assertEquals("a b", TextPolicy.requireTrimmed("a b", "obligatorio"));
    }

    @Test
    @DisplayName("RN-14: nulo, vacío o solo espacios lanza ValidationException con el mensaje recibido")
    void rejectsBlankValues() {
        for (String value : new String[]{null, "", "   ", "\t"}) {
            ValidationException ex = assertThrows(ValidationException.class,
                    () -> TextPolicy.requireTrimmed(value, "El nombre es obligatorio."));
            assertEquals("El nombre es obligatorio.", ex.getMessage());
        }
    }
}
