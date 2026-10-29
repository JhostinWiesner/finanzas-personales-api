package com.icesi.service.impl;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Currency;
import com.icesi.repository.ICurrencyRepository;
import com.icesi.service.ICurrencyService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CurrencyServiceImpl implements ICurrencyService {

    private final ICurrencyRepository currencyRepository;

    @Override
    public List<Currency> findAll() {
        return currencyRepository.findAll(Sort.by("code"));
    }

    @Override
    public Currency findByCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new ValidationException("El código de la moneda no puede estar vacío.");
        }
        String cleanCode = code.trim().toUpperCase();
        return currencyRepository.findById(cleanCode)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Moneda con código " + cleanCode + " no encontrada."));
    }
}
