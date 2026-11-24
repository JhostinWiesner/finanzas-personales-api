package com.icesi.dto;

import lombok.Data;

/** Formulario con el que un administrador restablece la contrasena de otra cuenta (sin pedir la anterior). */
@Data
public class PasswordResetForm {
    private String newPassword;
    private String confirmPassword;
}
