package com.icesi.service;

import com.icesi.service.result.InitialAccountOutcome;

/** La primera cuenta de una instalación: la de administrador y personal de quien despliega (prod-deploy). */
public interface IInitialAccountService {

    /**
     * Crea la cuenta con los roles ADMIN y USER solo si no existe ningún administrador. Nunca modifica una cuenta
     * existente y nunca lanza por datos faltantes o inválidos: lo deja en el registro y devuelve el motivo.
     */
    InitialAccountOutcome ensureInitialAccount(String email, String password, String fullName, String currencyCode);
}
