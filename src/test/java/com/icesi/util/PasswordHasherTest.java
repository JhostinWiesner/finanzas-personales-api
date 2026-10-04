package com.icesi.util;

import com.icesi.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;

@DisplayName("Tests para PasswordHasher")
class PasswordHasherTest {

    @Test
    @DisplayName("Constructor privado lanza UnsupportedOperationException")
    void testPrivateConstructor() throws Exception {
        Constructor<PasswordHasher> constructor = PasswordHasher.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        InvocationTargetException thrown = assertThrows(InvocationTargetException.class, constructor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, thrown.getCause());
    }

    @Test
    @DisplayName("Hash genera 64 caracteres hexadecimales consistentes")
    void testHashSuccess() {
        String rawPassword = "SecurePassword123!";
        String hash1 = PasswordHasher.hash(rawPassword);
        String hash2 = PasswordHasher.hash(rawPassword);

        assertNotNull(hash1);
        assertEquals(64, hash1.length());
        assertEquals(hash1, hash2);
    }

    @Test
    @DisplayName("Hash lanza ValidationException cuando la contraseña es nula o vacía")
    void testHashNullOrEmpty() {
        assertThrows(ValidationException.class, () -> PasswordHasher.hash(null));
        assertThrows(ValidationException.class, () -> PasswordHasher.hash(""));
        assertThrows(ValidationException.class, () -> PasswordHasher.hash("   "));
    }

    @Test
    @DisplayName("Matches retorna true cuando coincide la contraseña y false si no coincide")
    void testMatches() {
        String rawPassword = "StrongPassword456";
        String hash = PasswordHasher.hash(rawPassword);

        assertTrue(PasswordHasher.matches(rawPassword, hash));
        assertFalse(PasswordHasher.matches("WrongPassword", hash));
        assertFalse(PasswordHasher.matches(null, hash));
        assertFalse(PasswordHasher.matches(rawPassword, null));
        assertFalse(PasswordHasher.matches("", hash));
        assertFalse(PasswordHasher.matches(rawPassword, ""));
    }

    @Test
    @DisplayName("Validación de fortaleza de contraseña exitosa")
    void testValidatePasswordStrengthSuccess() {
        assertDoesNotThrow(() -> PasswordHasher.validatePasswordStrength("ValidPass1"));
        assertDoesNotThrow(() -> PasswordHasher.validatePasswordStrength("Icesi2026Secure!"));
    }

    @Test
    @DisplayName("Validación de fortaleza falla cuando es nula, vacía o corta")
    void testValidatePasswordStrengthFailures() {
        assertThrows(ValidationException.class, () -> PasswordHasher.validatePasswordStrength(null));
        assertThrows(ValidationException.class, () -> PasswordHasher.validatePasswordStrength(""));
        assertThrows(ValidationException.class, () -> PasswordHasher.validatePasswordStrength("Short1"));
        // Sin mayúscula
        assertThrows(ValidationException.class, () -> PasswordHasher.validatePasswordStrength("lowercase123"));
        // Sin minúscula
        assertThrows(ValidationException.class, () -> PasswordHasher.validatePasswordStrength("UPPERCASE123"));
        // Sin número
        assertThrows(ValidationException.class, () -> PasswordHasher.validatePasswordStrength("NoDigitsHere"));
    }

    @Test
    @DisplayName("Hash lanza IllegalStateException si el algoritmo no está disponible")
    void testHashNoSuchAlgorithm() {
        try (var mocked = mockStatic(MessageDigest.class)) {
            mocked.when(() -> MessageDigest.getInstance(anyString()))
                    .thenThrow(new NoSuchAlgorithmException("Algoritmo no disponible"));

            IllegalStateException ex = assertThrows(IllegalStateException.class,
                    () -> PasswordHasher.hash("Password123!"));
            assertTrue(ex.getMessage().contains("Error al calcular el hash"));
        }
    }
}
