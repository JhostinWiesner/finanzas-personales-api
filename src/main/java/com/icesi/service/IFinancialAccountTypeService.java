package com.icesi.service;

import com.icesi.model.FinancialAccountType;

import java.util.List;

public interface IFinancialAccountTypeService {

    List<FinancialAccountType> findAll();

    FinancialAccountType findById(Long id);

    FinancialAccountType create(FinancialAccountType type);

    FinancialAccountType update(Long id, FinancialAccountType changes);

    void delete(Long id);
}
