package com.icesi.service;

import com.icesi.exception.ConflictException;
import com.icesi.model.AccessAccount;
import com.icesi.model.UserSettings;
import org.springframework.stereotype.Component;

/**
 * Único punto que decide si dos cuentas pueden compartir un plan (RN-12). Los montos no se convierten, así que
 * hoy exige la misma moneda base; la futura conversión de monedas reemplaza esta regla.
 */
@Component
public class PlanCurrencyPolicy {

    public void requireCompatible(AccessAccount owner, AccessAccount invitee) {
        String inviteeCurrency = currencyOf(invitee);
        if (inviteeCurrency == null) {
            throw new ConflictException("La persona invitada todavía no ha elegido su moneda base.");
        }
        if (!inviteeCurrency.equals(currencyOf(owner))) {
            throw new ConflictException("Solo puedes invitar a personas con la misma moneda base del plan.");
        }
    }

    private String currencyOf(AccessAccount account) {
        UserSettings settings = account.getUserSettings();
        return settings == null ? null : settings.getCurrencyCode();
    }
}
