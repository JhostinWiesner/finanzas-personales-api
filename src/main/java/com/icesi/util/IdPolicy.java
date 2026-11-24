package com.icesi.util;

import com.icesi.exception.ValidationException;

/** Validacion de identificadores compartida por los servicios (un unico mensaje). */
public final class IdPolicy {

    private IdPolicy() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /** Lanza {@link ValidationException} (400) si el id es nulo, cero o negativo. */
    public static void requirePositive(Long id) {
        if (id == null || id <= 0) {
            throw new ValidationException("El identificador debe ser un número positivo.");
        }
    }
}
