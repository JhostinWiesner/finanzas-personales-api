package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.model.FinancialAccountType;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.IFinancialAccountTypeRepository;
import com.icesi.service.IFinancialAccountTypeService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FinancialAccountTypeServiceImpl implements IFinancialAccountTypeService {

    private final IFinancialAccountTypeRepository typeRepository;
    private final IFinancialAccountRepository accountRepository;

    @Override
    public List<FinancialAccountType> findAll() {
        return typeRepository.findAll(Sort.by("name"));
    }

    @Override
    public FinancialAccountType findById(Long id) {
        return typeRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Tipo de cuenta con ID " + id + " no encontrado."));
    }

    @Override
    @Transactional
    public FinancialAccountType create(FinancialAccountType type) {
        String name = type.getName().trim();
        if (typeRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Ya existe un tipo de cuenta con el nombre '" + name + "'.");
        }
        type.setName(name);
        return typeRepository.save(type);
    }

    @Override
    @Transactional
    public FinancialAccountType update(Long id, FinancialAccountType changes) {
        FinancialAccountType existing = findById(id);
        String name = changes.getName().trim();
        if (typeRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Ya existe un tipo de cuenta con el nombre '" + name + "'.");
        }
        existing.setName(name);
        return typeRepository.save(existing);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        FinancialAccountType existing = findById(id);
        if (accountRepository.existsByFinancialAccountType_Id(id)) {
            throw new ConflictException("No se puede eliminar un tipo de cuenta con cuentas asociadas.");
        }
        typeRepository.delete(existing);
    }
}
