package com.icesi.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "La contraseña actual es obligatoria.") String currentPassword,
        @NotBlank(message = "La nueva contraseña es obligatoria.")
        @Size(max = 72, message = "La contraseña no puede superar 72 caracteres.") String newPassword,
        @NotBlank(message = "La confirmación de la contraseña es obligatoria.") String confirmPassword
) {

    public boolean passwordsMatch() {
        return newPassword != null && newPassword.equals(confirmPassword);
    }
}
