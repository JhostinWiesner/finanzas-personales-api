package com.icesi.service;

import com.icesi.service.result.AccountBalance;

public interface IBalanceService {

    AccountBalance getBalance(Long accessAccountId, Long accountId);
}
