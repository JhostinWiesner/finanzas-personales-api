package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IBudgetRepository;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IRecurringTransactionRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.ICategoryService;
import com.icesi.service.OwnershipLookup;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryServiceImpl implements ICategoryService {

    private static final Character INCOME = 'I';
    private static final Character EXPENSE = 'G';

    private final ICategoryRepository categoryRepository;
    private final IAccessAccountRepository accessAccountRepository;
    private final ITransactionRepository transactionRepository;
    private final IRecurringTransactionRepository recurringRepository;
    private final IBudgetRepository budgetRepository;
    private final OwnershipLookup ownershipLookup;

    @Override
    public List<Category> findAll(Long accessAccountId, Character type) {
        if (type == null) {
            return categoryRepository.findVisible(accessAccountId);
        }
        if (!INCOME.equals(type) && !EXPENSE.equals(type)) {
            throw new ValidationException("El tipo debe ser 'I' (ingreso) o 'G' (gasto).");
        }
        return categoryRepository.findVisibleByType(accessAccountId, type);
    }

    @Override
    public Category findById(Long accessAccountId, Long id) {
        return ownershipLookup.visibleCategory(accessAccountId, id);
    }

    @Override
    @Transactional
    public Category create(Long accessAccountId, boolean admin, boolean financeWriter, boolean global,
                           Category category) {
        if (global && !admin) {
            throw new AccessDeniedException("Solo un administrador puede crear categorías globales.");
        }
        if (!global && !financeWriter) {
            throw new AccessDeniedException("Solo quien gestiona finanzas puede crear categorías propias.");
        }
        String name = category.getName().trim();
        if (global) {
            if (categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase(name)) {
                throw duplicated(name);
            }
            category.setAccessAccount(null);
        } else {
            if (categoryRepository.existsByAccessAccount_IdAndNameIgnoreCase(accessAccountId, name)
                    || categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase(name)) {
                throw duplicated(name);
            }
            AccessAccount owner = accessAccountRepository.findById(accessAccountId)
                    .orElseThrow(() -> new EntityNotFoundException("No se encontró la cuenta de acceso."));
            category.setAccessAccount(owner);
        }
        category.setName(name);
        return categoryRepository.save(category);
    }

    @Override
    @Transactional
    public Category update(Long accessAccountId, boolean admin, boolean financeWriter, Long id, Category changes) {
        Category existing = findModifiable(accessAccountId, admin, financeWriter, id);
        String name = changes.getName().trim();
        if (!name.equals(existing.getName())) {
            assertNameAvailable(accessAccountId, existing, name);
        }
        existing.setName(name);
        existing.setType(changes.getType());
        return categoryRepository.save(existing);
    }

    @Override
    @Transactional
    public void delete(Long accessAccountId, boolean admin, boolean financeWriter, Long id) {
        categoryRepository.delete(findModifiable(accessAccountId, admin, financeWriter, id));
    }

    /**
     * Pasos comunes de update y delete: visibilidad (404), permiso sobre globales (403), permiso sobre propias (403)
     * y uso (409). El 404 va primero para que una categoría ajena nunca revele su existencia con un 403.
     */
    private Category findModifiable(Long accessAccountId, boolean admin, boolean financeWriter, Long id) {
        Category existing = findById(accessAccountId, id);
        boolean global = existing.getAccessAccount() == null;
        if (global && !admin) {
            throw new AccessDeniedException("Solo un administrador puede modificar categorías globales.");
        }
        if (!global && !financeWriter) {
            throw new AccessDeniedException("Solo quien gestiona finanzas puede modificar categorías propias.");
        }
        assertNotInUse(id);
        return existing;
    }

    private void assertNotInUse(Long categoryId) {
        if (transactionRepository.existsByCategory_Id(categoryId)
                || recurringRepository.existsByCategory_Id(categoryId)
                || budgetRepository.existsByCategory_Id(categoryId)) {
            throw new ConflictException(
                    "No se puede modificar ni eliminar una categoría con movimientos, recurrentes o presupuestos.");
        }
    }

    private void assertNameAvailable(Long accessAccountId, Category existing, String name) {
        Long id = existing.getId();
        if (existing.getAccessAccount() == null) {
            if (categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCaseAndIdNot(name, id)) {
                throw duplicated(name);
            }
            return;
        }
        boolean onlyCapitalizationChanged = name.equalsIgnoreCase(existing.getName());
        if (categoryRepository.existsByAccessAccount_IdAndNameIgnoreCaseAndIdNot(accessAccountId, name, id)
                || (!onlyCapitalizationChanged
                    && categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase(name))) {
            throw duplicated(name);
        }
    }

    private ConflictException duplicated(String name) {
        return new ConflictException("Ya existe una categoría con el nombre '" + name + "'.");
    }
}
