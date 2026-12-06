package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.UserSettings;

public interface IUserSettingsRepository extends JpaRepository<UserSettings, Long> {


    boolean existsByCurrencyCode(String currencyCode);

}
