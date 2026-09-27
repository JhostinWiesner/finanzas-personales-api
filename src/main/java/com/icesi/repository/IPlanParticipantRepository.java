package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.PlanParticipant;

public interface IPlanParticipantRepository extends JpaRepository<PlanParticipant, Long> {
    
}
