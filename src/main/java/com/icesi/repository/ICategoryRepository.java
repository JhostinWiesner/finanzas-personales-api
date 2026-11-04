package com.icesi.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.icesi.model.Category;

public interface ICategoryRepository extends JpaRepository<Category, Long> {

    @Query("""
            SELECT c FROM Category c
            WHERE c.id = :id AND (c.accessAccount IS NULL OR c.accessAccount.id = :accessAccountId)
            """)
    Optional<Category> findVisibleById(@Param("id") Long id, @Param("accessAccountId") Long accessAccountId);
}
