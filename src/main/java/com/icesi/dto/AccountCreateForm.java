package com.icesi.dto;

import lombok.Data;

/** Formulario con el que un administrador crea una cuenta en {@code /mvc/admin/users/new}. */
@Data
public class AccountCreateForm {
    private String fullName;
    private String email;
    private String password;
    private String confirmPassword;
    /** Solo se usa con el rol USER; con ADMIN se ignora. */
    private Long academicProgramId;
    /** Solo se usa con el rol USER; con ADMIN se ignora. Vacio = moneda por defecto. */
    private String currencyCode;
    private String roleName = "USER";
}
