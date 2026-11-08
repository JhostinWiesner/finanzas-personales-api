package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.IFinancialAccountTypeRepository;
import com.icesi.repository.IPlanContributionRepository;
import com.icesi.repository.IRecurringTransactionRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.IFinancialAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FinancialAccountServiceImpl implements IFinancialAccountService {

    private static final Character ACTIVE = 'A';
    private static final Character ARCHIVED = 'R';

    private final IFinancialAccountRepository accountRepository;
    private final IFinancialAccountTypeRepository typeRepository;
    private final IAccessAccountRepository accessAccountRepository;
    private final ITransactionRepository transactionRepository;
    private final IRecurringTransactionRepository recurringRepository;
    private final IPlanContributionRepository contributionRepository;

    @Override
    public List<FinancialAccount> findAll(Long accessAccountId, Character status) {
        if (status == null) {
            return accountRepository.findByAccessAccount_IdOrderByNameAsc(accessAccountId);
        }
        if (!ACTIVE.equals(status) && !ARCHIVED.equals(status)) {
            throw new ValidationException("El estado debe ser 'A' (activa) o 'R' (archivada).");
        }
        return accountRepository.findByAccessAccount_IdAndStatusOrderByNameAsc(accessAccountId, status);
    }

    @Override
    public FinancialAccount findById(Long accessAccountId, Long id) {
        return accountRepository.findByIdAndAccessAccount_Id(id, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Cuenta financiera con ID " + id + " no encontrada."));
    }

    @Override
    @Transactional
    public FinancialAccount create(Long accessAccountId, FinancialAccount account, Long accountTypeId) {
        FinancialAccountType type = findType(accountTypeId);
        AccessAccount owner = accessAccountRepository.findById(accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró la cuenta de acceso."));
        account.setName(account.getName().trim());
        account.setAccessAccount(owner);
        account.setFinancialAccountType(type);
        account.setStatus(ACTIVE);
        return accountRepository.save(account);
    }

    @Override
    @Transactional
    public FinancialAccount update(Long accessAccountId, Long id, FinancialAccount changes, Long accountTypeId) {
        FinancialAccount existing = findById(accessAccountId, id);
        FinancialAccountType type = findType(accountTypeId);
        existing.setName(changes.getName().trim());
        existing.setFinancialAccountType(type);
        if (changes.getStatus() != null) {
            existing.setStatus(changes.getStatus());
        }
        // initialBalance nunca se modifica después de crear la cuenta (RN-06).
        return accountRepository.save(existing);
    }

    @Override
    @Transactional
    public void delete(Long accessAccountId, Long id) {
        FinancialAccount existing = findById(accessAccountId, id);
        if (transactionRepository.existsByFinancialAccount_Id(id)
                || recurringRepository.existsByFinancialAccount_Id(id)
                || contributionRepository.existsByFinancialAccount_Id(id)) {
            throw new ConflictException("No se puede eliminar una cuenta con movimientos, recurrentes o aportes. "
                    + "Archívela en su lugar.");
        }
        accountRepository.delete(existing);
    }

    private FinancialAccountType findType(Long accountTypeId) {
        return typeRepository.findById(accountTypeId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Tipo de cuenta con ID " + accountTypeId + " no encontrado."));
    }
}
