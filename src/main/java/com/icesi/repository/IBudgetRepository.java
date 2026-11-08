package com.icesi.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.icesi.model.Budget;

public interface IBudgetRepository extends JpaRepository<Budget, Long> {

    boolean existsByCategory_Id(Long categoryId);
public interface IBudgetRepository extends JpaRepository<Budget, Long>, JpaSpecificationExecutor<Budget> {

    @EntityGraph(attributePaths = "category")
    Optional<Budget> findByIdAndAccessAccount_Id(Long id, Long accessAccountId);

    @Override
    @EntityGraph(attributePaths = "category")
    List<Budget> findAll(Specification<Budget> spec, Sort sort);

    @EntityGraph(attributePaths = "category")
    List<Budget> findByAccessAccount_IdAndMonthAndYear(Long accessAccountId, Integer month, Integer year);

    boolean existsByAccessAccount_IdAndMonthAndYear(Long accessAccountId, Integer month, Integer year);

    boolean existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(
            Long accessAccountId, Long categoryId, Integer month, Integer year);
}
