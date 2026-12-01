package com.icesi.service;

import com.icesi.model.Category;

import java.util.List;

public interface ICategoryService {

    List<Category> findAll(Long accessAccountId, Character type);

    Category findById(Long accessAccountId, Long id);

    Category create(Long accessAccountId, boolean admin, boolean financeWriter, boolean global, Category category);

    Category update(Long accessAccountId, boolean admin, boolean financeWriter, Long id, Category changes);

    void delete(Long accessAccountId, boolean admin, boolean financeWriter, Long id);
}
