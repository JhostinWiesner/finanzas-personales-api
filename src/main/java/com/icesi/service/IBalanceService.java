package com.icesi.service;

import com.icesi.service.result.AccountBalance;
import com.icesi.service.result.ConsolidatedBalance;

public interface IBalanceService {

    AccountBalance getBalance(Long accessAccountId, Long accountId);

    /** Suma el saldo de las cuentas activas del usuario, ordenadas por id; reutiliza {@link #getBalance}. */
    ConsolidatedBalance getConsolidatedBalance(Long accessAccountId);
}
