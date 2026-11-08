package com.icesi.service;

import com.icesi.model.FinancialAccount;

import java.util.List;

public interface IFinancialAccountService {

    List<FinancialAccount> findAll(Long accessAccountId, Character status);

    FinancialAccount findById(Long accessAccountId, Long id);

    FinancialAccount create(Long accessAccountId, FinancialAccount account, Long accountTypeId);

    FinancialAccount update(Long accessAccountId, Long id, FinancialAccount changes, Long accountTypeId);

    void delete(Long accessAccountId, Long id);
}
