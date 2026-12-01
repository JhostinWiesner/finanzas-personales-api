package com.icesi.service;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IFinancialAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Unica implementacion de «cuenta financiera propia» y «categoria visible»: un recurso ajeno se trata como
 * inexistente (404). No valida el id (un id no positivo tampoco aparece en el repositorio: 404) y no abre
 * transacciones propias.
 */
@Component
@RequiredArgsConstructor
public class OwnershipLookup {

    private final IFinancialAccountRepository financialAccountRepository;
    private final ICategoryRepository categoryRepository;

    /** La cuenta financiera del usuario, o 404 si es ajena o no existe. */
    public FinancialAccount ownFinancialAccount(Long accessAccountId, Long financialAccountId) {
        return financialAccountRepository.findByIdAndAccessAccount_Id(financialAccountId, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Cuenta financiera con ID " + financialAccountId + " no encontrada."));
    }

    /** La categoria global o propia del usuario, o 404 si es ajena o no existe. */
    public Category visibleCategory(Long accessAccountId, Long categoryId) {
        return categoryRepository.findVisibleById(categoryId, accessAccountId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Categoría con ID " + categoryId + " no encontrada."));
    }
}
