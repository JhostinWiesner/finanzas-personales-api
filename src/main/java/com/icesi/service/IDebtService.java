package com.icesi.service;

import com.icesi.service.result.DebtSummary;

import com.icesi.model.Debt;
import com.icesi.service.result.DebtBalance;

import java.util.List;

public interface IDebtService {
    DebtSummary getSummary(Long accessAccountId);
    List<Debt> findAll(Long accessAccountId);
    Debt findById(Long accessAccountId, Long id);
    Debt create(Long accessAccountId, Debt debt);
    Debt update(Long accessAccountId, Long id, Debt changes);
    void delete(Long accessAccountId, Long id);
    DebtBalance getBalance(Long accessAccountId, Long id);
}
