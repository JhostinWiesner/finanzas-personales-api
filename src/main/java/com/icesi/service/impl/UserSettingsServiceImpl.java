package com.icesi.service.impl;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Currency;
import com.icesi.model.UserSettings;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IUserSettingsRepository;
import com.icesi.service.ICurrencyService;
import com.icesi.service.IUserSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class UserSettingsServiceImpl implements IUserSettingsService {

    private final IUserSettingsRepository userSettingsRepository;
    private final IAccessAccountRepository accessAccountRepository;
    private final ICurrencyService currencyService;

    @Override
    public UserSettings createOrUpdateSettings(Long accountId, String currencyCode) {
        if (accountId == null) {
            throw new ValidationException("El ID de la cuenta no puede ser nulo.");
        }

        AccessAccount account = accessAccountRepository.findById(accountId)
                .orElseThrow(
                        () -> new EntityNotFoundException("Cuenta de acceso con ID " + accountId + " no encontrada."));

        boolean hasUsuarioRole = account.getRoles() != null && account.getRoles().stream()
                .anyMatch(r -> r.getName() != null && "USER".equalsIgnoreCase(r.getName()));

        if (!hasUsuarioRole) {
            throw new ValidationException("Solo las cuentas con rol 'USER' pueden tener una configuración de usuario.");
        }

        Currency currency = currencyService.findByCodeOrDefault(currencyCode);

        UserSettings settings = userSettingsRepository.findById(accountId)
                .orElse(null);

        if (settings == null) {
            settings = UserSettings.builder()
                    .accessAccount(account)
                    .currency(currency)
                    .build();
            account.setUserSettings(settings);
        } else {
            settings.setCurrency(currency);
        }

        return userSettingsRepository.save(settings);
    }

    @Override
    @Transactional(readOnly = true)
    public UserSettings findByAccountId(Long accountId) {
        if (accountId == null) {
            throw new ValidationException("El ID de la cuenta no puede ser nulo.");
        }
        return userSettingsRepository.findById(accountId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Configuración de usuario con ID de cuenta " + accountId + " no encontrada."));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserSettings> findAll(Pageable pageable) {
        Pageable effectivePageable = pageable != null ? pageable : PageRequest.of(0, 10);
        return userSettingsRepository.findAll(effectivePageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSettings> findByCurrency(String currencyCode) {
        if (currencyCode == null || currencyCode.trim().isEmpty()) {
            throw new ValidationException("La moneda no puede estar vacía.");
        }
        return userSettingsRepository.findByCurrencyCode(currencyCode.trim().toUpperCase(Locale.ROOT));
    }

    @Override
    public UserSettings updateCurrency(Long accountId, String currencyCode) {
        UserSettings settings = findByAccountId(accountId);
        if (currencyCode == null || currencyCode.trim().isEmpty()) {
            throw new ValidationException("La nueva moneda no puede estar vacía.");
        }
        settings.setCurrency(currencyService.findByCode(currencyCode));
        return userSettingsRepository.save(settings);
    }

    @Override
    public void deleteSettings(Long accountId) {
        UserSettings settings = findByAccountId(accountId);
        if (settings.getAccessAccount() != null) {
            settings.getAccessAccount().setUserSettings(null);
        }
        userSettingsRepository.delete(settings);
    }
}
