package com.icesi.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Tests para Excepciones Personalizadas")
class ExceptionTest {

    @Test
    @DisplayName("EntityNotFoundException preserva el mensaje")
    void testEntityNotFoundException() {
        EntityNotFoundException ex = new EntityNotFoundException("Elemento no encontrado");
        assertEquals("Elemento no encontrado", ex.getMessage());
    }

    @Test
    @DisplayName("ValidationException preserva el mensaje")
    void testValidationException() {
        ValidationException ex = new ValidationException("Error de validacion");
        assertEquals("Error de validacion", ex.getMessage());
    }

    @Test
    @DisplayName("ConflictException preserva el mensaje")
    void testConflictException() {
        ConflictException ex = new ConflictException("Error de conflicto");
        assertEquals("Error de conflicto", ex.getMessage());
    }
}
