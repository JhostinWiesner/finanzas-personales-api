package com.icesi.service;

import com.icesi.model.UserSettings;

public interface IUserSettingsService {

    UserSettings findByAccountId(Long accountId);

    /**
     * Fija la moneda base de una cuenta con acceso a las finanzas que todavía no la tiene.
     * La moneda no se puede cambiar después.
     */
    UserSettings chooseCurrency(Long accountId, String currencyCode);
}
