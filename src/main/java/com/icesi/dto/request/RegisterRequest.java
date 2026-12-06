package com.icesi.dto.request;

import com.icesi.util.SupportedCurrency;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "El correo es obligatorio.")
        @Email(message = "El correo no tiene un formato válido.")
        @Size(max = 150, message = "El correo no puede superar 150 caracteres.") String email,
        @NotBlank(message = "El nombre completo es obligatorio.")
        @Size(max = 150, message = "El nombre no puede superar 150 caracteres.") String fullName,
        @NotBlank(message = "La contraseña es obligatoria.")
        @Size(max = 72, message = "La contraseña no puede superar 72 caracteres.") String password,
        @NotBlank(message = "La confirmación de la contraseña es obligatoria.") String confirmPassword,
        @NotBlank(message = "La moneda es obligatoria.")
        @SupportedCurrency String currencyCode
) {

    /** El correo y la moneda se aceptan con espacios en los extremos: se recortan antes de validarlos. */
    public RegisterRequest {
        email = email == null ? null : email.trim();
        currencyCode = currencyCode == null ? null : currencyCode.trim();
    }

    public boolean passwordsMatch() {
        return password != null && password.equals(confirmPassword);
    }
}
