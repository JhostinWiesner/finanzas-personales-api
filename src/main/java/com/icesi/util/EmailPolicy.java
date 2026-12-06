package com.icesi.util;

import com.icesi.exception.ValidationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;

/**
 * Regla del correo de una cuenta: formato válido (la misma de {@code @Email}) y largo de la columna.
 * No hay restricción de dominio. La usan los caminos que no validan un request de la API.
 */
public final class EmailPolicy {

    private static final int MAX_LENGTH = 150;
    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    private EmailPolicy() {
    }

    public static void requireValid(String email) {
        if (email == null || email.isBlank()) {
            throw new ValidationException("El correo electronico es obligatorio.");
        }
        String trimmed = email.trim();
        if (trimmed.length() > MAX_LENGTH) {
            throw new ValidationException("El correo no puede superar " + MAX_LENGTH + " caracteres.");
        }
        if (!VALIDATOR.validate(new Candidate(trimmed)).isEmpty()) {
            throw new ValidationException("El correo no tiene un formato válido.");
        }
    }

    private record Candidate(@Email String email) {
    }
}
