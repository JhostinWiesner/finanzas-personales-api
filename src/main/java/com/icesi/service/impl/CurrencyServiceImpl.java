package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.Currency;
import com.icesi.repository.ICurrencyRepository;
import com.icesi.repository.IUserSettingsRepository;
import com.icesi.service.ICurrencyService;
import com.icesi.util.TextPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CurrencyServiceImpl implements ICurrencyService {

    /** Moneda por defecto del registro y de las preferencias; no se puede eliminar. */
    private static final String DEFAULT_CODE = "COP";
    private static final Pattern CODE_FORMAT = Pattern.compile("[A-Z]{3}");

    private final ICurrencyRepository currencyRepository;
    private final IUserSettingsRepository userSettingsRepository;

    @Override
    public List<Currency> findAll() {
        return currencyRepository.findAll(Sort.by("code"));
    }

    @Override
    public Currency findByCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new ValidationException("El código de la moneda no puede estar vacío.");
        }
        String cleanCode = code.trim().toUpperCase(Locale.ROOT);
        return currencyRepository.findById(cleanCode)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Moneda con código " + cleanCode + " no encontrada."));
    }

    @Override
    public Currency findByCodeOrDefault(String code) {
        return findByCode(code == null || code.trim().isEmpty() ? DEFAULT_CODE : code);
    }

    @Override
    @Transactional
    public Currency create(Currency currency) {
        String code = normalizeCode(currency.getCode());
        String name = TextPolicy.requireTrimmed(currency.getName(), "El nombre de la moneda es obligatorio.");
        String symbol = TextPolicy.requireTrimmed(currency.getSymbol(), "El símbolo de la moneda es obligatorio.");
        if (currencyRepository.existsById(code)) {
            throw new ConflictException("Ya existe una moneda con el código " + code + ".");
        }
        return currencyRepository.save(Currency.builder().code(code).name(name).symbol(symbol).build());
    }

    @Override
    @Transactional
    public Currency update(String code, Currency changes) {
        Currency currency = findByCode(code);
        currency.setName(TextPolicy.requireTrimmed(changes.getName(), "El nombre de la moneda es obligatorio."));
        currency.setSymbol(TextPolicy.requireTrimmed(changes.getSymbol(), "El símbolo de la moneda es obligatorio."));
        return currencyRepository.save(currency);
    }

    @Override
    @Transactional
    public void delete(String code) {
        Currency currency = findByCode(code);
        if (DEFAULT_CODE.equals(currency.getCode())) {
            throw new ConflictException("No se puede eliminar la moneda " + DEFAULT_CODE
                    + " porque es la moneda por defecto.");
        }
        if (userSettingsRepository.existsByCurrencyCode(currency.getCode())) {
            throw new ConflictException("No se puede eliminar la moneda " + currency.getCode()
                    + " porque está en uso por al menos un usuario.");
        }
        currencyRepository.delete(currency);
        // Fuerza el DELETE aquí: una carrera con la FK de user_settings sale como 409 y no al confirmar la transacción.
        currencyRepository.flush();
    }

    private String normalizeCode(String code) {
        String clean = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        if (!CODE_FORMAT.matcher(clean).matches()) {
            throw new ValidationException("El código de la moneda debe tener exactamente 3 letras (A-Z).");
        }
        return clean;
    }
}
