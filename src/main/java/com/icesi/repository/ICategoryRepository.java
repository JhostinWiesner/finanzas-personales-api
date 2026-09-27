package com.icesi.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.icesi.model.Category;

public interface ICategoryRepository extends JpaRepository<Category, Long> {
    
}
