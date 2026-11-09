package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.UserSettings;

import java.util.List;

public interface IUserSettingsRepository extends JpaRepository<UserSettings, Long> {

    List<UserSettings> findByAcademicProgramId(Long academicProgramId);

    List<UserSettings> findByCurrencyCode(String currencyCode);

    boolean existsByCurrencyCode(String currencyCode);

    boolean existsByAcademicProgramId(Long academicProgramId);
}
