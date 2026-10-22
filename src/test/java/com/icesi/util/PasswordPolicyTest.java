package com.icesi.util;

import com.icesi.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Tests para PasswordHasher")
class PasswordPolicyTest {

    @Test
    @DisplayName("Constructor privado lanza UnsupportedOperationException")
    void testPrivateConstructor() throws Exception {
        Constructor<PasswordPolicy> constructor = PasswordPolicy.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        InvocationTargetException thrown = assertThrows(InvocationTargetException.class, constructor::newInstance);
        assertInstanceOf(UnsupportedOperationException.class, thrown.getCause());
    }

    @Test
    @DisplayName("Validación de fortaleza de contraseña exitosa")
    void testValidatePasswordStrengthSuccess() {
        assertDoesNotThrow(() -> PasswordPolicy.validatePasswordStrength("ValidPass1"));
        assertDoesNotThrow(() -> PasswordPolicy.validatePasswordStrength("Icesi2026Secure!"));
    }

    @Test
    @DisplayName("Validación de fortaleza falla cuando es nula, vacía o corta")
    void testValidatePasswordStrengthFailures() {
        assertThrows(ValidationException.class, () -> PasswordPolicy.validatePasswordStrength(null));
        assertThrows(ValidationException.class, () -> PasswordPolicy.validatePasswordStrength(""));
        assertThrows(ValidationException.class, () -> PasswordPolicy.validatePasswordStrength("Short1"));
        // Sin mayúscula
        assertThrows(ValidationException.class, () -> PasswordPolicy.validatePasswordStrength("lowercase123"));
        // Sin minúscula
        assertThrows(ValidationException.class, () -> PasswordPolicy.validatePasswordStrength("UPPERCASE123"));
        // Sin número
        assertThrows(ValidationException.class, () -> PasswordPolicy.validatePasswordStrength("NoDigitsHere"));
    }

}
