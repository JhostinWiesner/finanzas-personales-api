package com.icesi.util;

import com.icesi.exception.ValidationException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class PasswordHasher {

    private static final String ALGORITHM = "SHA-256";

    private PasswordHasher() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    public static String hash(String rawPassword) {
        if (rawPassword == null || rawPassword.trim().isEmpty()) {
            throw new ValidationException("La contrase\u00f1a no puede estar vac\u00eda.");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
            byte[] encodedhash = digest.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder(2 * encodedhash.length);
            for (byte b : encodedhash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Error al calcular el hash de la contrase\u00f1a.", e);
        }
    }

    public static boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null || rawPassword.trim().isEmpty() || storedHash.trim().isEmpty()) {
            return false;
        }
        String computedHash = hash(rawPassword);
        return MessageDigest.isEqual(
                computedHash.getBytes(StandardCharsets.UTF_8),
                storedHash.getBytes(StandardCharsets.UTF_8)
        );
    }

    public static void validatePasswordStrength(String password) {
        if (password == null || password.trim().isEmpty()) {
            throw new ValidationException("La contrase\u00f1a no puede estar vac\u00eda.");
        }
        if (password.length() < 8) {
            throw new ValidationException("La contrase\u00f1a debe tener al menos 8 caracteres.");
        }
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);

        if (!hasDigit || !hasUpper || !hasLower) {
            throw new ValidationException("La contrase\u00f1a debe contener al menos una may\u00fascula, una min\u00fascula y un n\u00famero.");
        }
    }
}
