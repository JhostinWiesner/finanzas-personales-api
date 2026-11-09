package com.icesi.util;

import com.icesi.exception.ValidationException;

/** Reglas comunes para textos de entrada que deben llegar recortados y no vacíos. */
public final class TextPolicy {

    private TextPolicy() {
    }

    /**
     * Devuelve el texto sin espacios al inicio ni al final.
     *
     * @throws ValidationException con {@code message} si el valor es nulo, vacío o solo tiene espacios
     */
    public static String requireTrimmed(String value, String message) {
        String clean = value == null ? "" : value.trim();
        if (clean.isEmpty()) {
            throw new ValidationException(message);
        }
        return clean;
    }
}
