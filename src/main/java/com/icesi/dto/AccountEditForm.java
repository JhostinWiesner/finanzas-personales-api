package com.icesi.dto;

import lombok.Data;

/** Formulario con el que un administrador edita nombre, correo y foto de una cuenta. */
@Data
public class AccountEditForm {
    private String fullName;
    /** En la propia cuenta del administrador no se modifica: el servidor ignora el valor recibido. */
    private String email;
    /** Vacio = no cambia la foto actual. */
    private String photo;
}
