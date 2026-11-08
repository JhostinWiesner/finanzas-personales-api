package com.icesi.service;

import com.icesi.model.Budget;

import java.util.List;

public interface IBudgetService {

    List<Budget> findAll(Long accessAccountId, Integer month, Integer year);

    Budget findById(Long accessAccountId, Long id);

    Budget create(Long accessAccountId, Budget budget, Long categoryId);

    Budget update(Long accessAccountId, Long id, Budget changes);

    void delete(Long accessAccountId, Long id);
}
