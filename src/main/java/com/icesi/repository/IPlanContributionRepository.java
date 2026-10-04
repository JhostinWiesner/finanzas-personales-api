package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.PlanContribution;

public interface IPlanContributionRepository extends JpaRepository<PlanContribution, Long> {
    
}
