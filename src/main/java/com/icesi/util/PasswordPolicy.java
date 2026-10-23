package com.icesi.util;

import com.icesi.exception.ValidationException;

public final class PasswordPolicy {

    private PasswordPolicy() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static void validatePasswordStrength(String password) {
        if (password == null || password.trim().isEmpty()) {
            throw new ValidationException("La contrasena no puede estar vacia.");
        }
        if (password.length() < 8) {
            throw new ValidationException("La contrasena debe tener al menos 8 caracteres.");
        }
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);

        if (!hasDigit || !hasUpper || !hasLower) {
            throw new ValidationException("La contrasena debe contener al menos una mayuscula, una minuscula y un numero.");
        }
    }
}
