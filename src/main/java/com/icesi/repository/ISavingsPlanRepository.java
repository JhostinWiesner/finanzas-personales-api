package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.SavingsPlan;

public interface ISavingsPlanRepository extends JpaRepository<SavingsPlan, Long> {
    
}
