package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Currency;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.model.UserSettings;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IUserSettingsRepository;
import com.icesi.service.ICurrencyService;
import com.icesi.service.IUserSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class UserSettingsServiceImpl implements IUserSettingsService {

    private static final String USER_ROLE = "USER";
    /** Con cualquiera de estos permisos la cuenta usa las finanzas, venga del rol que venga. */
    private static final Set<String> FINANCE_PERMISSIONS = Set.of("FINANCE_READ", "FINANCE_WRITE", "SAVINGS_MANAGE");

    private final IUserSettingsRepository userSettingsRepository;
    private final IAccessAccountRepository accessAccountRepository;
    private final ICurrencyService currencyService;

    @Override
    public UserSettings chooseCurrency(Long accountId, String currencyCode) {
        if (accountId == null) {
            throw new ValidationException("El ID de la cuenta no puede ser nulo.");
        }

        AccessAccount account = accessAccountRepository.findById(accountId)
                .orElseThrow(
                        () -> new EntityNotFoundException("Cuenta de acceso con ID " + accountId + " no encontrada."));

        if (userSettingsRepository.existsById(accountId)) {
            throw new ConflictException("La moneda base ya está definida y no se puede cambiar.");
        }
        if (!usesFinances(account)) {
            throw new ValidationException(
                    "Solo las cuentas con acceso a las funciones financieras pueden elegir una moneda base.");
        }

        Currency currency = currencyService.findByCode(currencyCode);
        UserSettings settings = UserSettings.builder()
                .accessAccount(account)
                .currency(currency)
                .build();
        account.setUserSettings(settings);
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

    private boolean usesFinances(AccessAccount account) {
        return account.getRoles() != null && account.getRoles().stream().anyMatch(this::grantsFinances);
    }

    private boolean grantsFinances(Role role) {
        if (USER_ROLE.equalsIgnoreCase(role.getName())) {
            return true;
        }
        return role.getPermissions() != null && role.getPermissions().stream()
                .map(Permission::getName)
                .anyMatch(name -> name != null && FINANCE_PERMISSIONS.contains(name));
    }
}
