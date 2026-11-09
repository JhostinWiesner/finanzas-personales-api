package com.icesi.service.impl;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.model.FinancialAccount;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.IPlanContributionRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.IBalanceService;
import com.icesi.service.result.AccountBalance;
import com.icesi.service.result.ConsolidatedBalance;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BalanceServiceImpl implements IBalanceService {

    private static final Character ACTIVE = 'A';

    private final IFinancialAccountRepository accountRepository;
    private final ITransactionRepository transactionRepository;
    private final IPlanContributionRepository contributionRepository;

    /** Único lugar de la fórmula: saldo = inicial + neto de movimientos − aportes activos. */
    @Override
    public AccountBalance getBalance(Long accessAccountId, Long accountId) {
        FinancialAccount account = accountRepository.findByIdAndAccessAccount_Id(accountId, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Cuenta financiera con ID " + accountId + " no encontrada."));
        return calculate(account);
    }

    /** RF11: total de las cuentas activas (estado 'A'); las archivadas no suman ni aparecen. */
    @Override
    public ConsolidatedBalance getConsolidatedBalance(Long accessAccountId) {
        List<AccountBalance> balances = accountRepository
                .findByAccessAccount_IdAndStatusOrderByIdAsc(accessAccountId, ACTIVE)
                .stream()
                .map(this::calculate)
                .toList();
        BigDecimal total = balances.stream()
                .map(AccountBalance::currentBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ConsolidatedBalance(scale(total), balances);
    }

    /** La fórmula vive aquí; la usan {@link #getBalance} y el consolidado sobre una cuenta ya cargada. */
    private AccountBalance calculate(FinancialAccount account) {
        Long accountId = account.getId();
        BigDecimal initial = scale(account.getInitialBalance());
        BigDecimal net = scale(transactionRepository.sumSignedAmountByAccount(accountId));
        BigDecimal contributions = scale(contributionRepository.sumActiveContributionsByAccount(accountId));
        BigDecimal current = initial.add(net).subtract(contributions);
        return new AccountBalance(accountId, initial, net, contributions, current);
    }

    private BigDecimal scale(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
