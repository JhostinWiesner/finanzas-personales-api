package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.Budget;

public interface IBudgetRepository extends JpaRepository<Budget, Long> {

    boolean existsByCategory_Id(Long categoryId);
}
