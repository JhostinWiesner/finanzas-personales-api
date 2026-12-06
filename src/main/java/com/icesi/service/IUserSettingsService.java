package com.icesi.service;

import com.icesi.model.UserSettings;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface IUserSettingsService {

    UserSettings createOrUpdateSettings(Long accountId, String currencyCode);

    UserSettings findByAccountId(Long accountId);

    Page<UserSettings> findAll(Pageable pageable);

    List<UserSettings> findByCurrency(String currencyCode);

    UserSettings updateCurrency(Long accountId, String currencyCode);

    void deleteSettings(Long accountId);
}
