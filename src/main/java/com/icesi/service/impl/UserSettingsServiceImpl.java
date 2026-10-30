package com.icesi.service.impl;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.AcademicProgram;
import com.icesi.model.Currency;
import com.icesi.model.UserSettings;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IUserSettingsRepository;
import com.icesi.service.IAcademicProgramService;
import com.icesi.service.ICurrencyService;
import com.icesi.service.IUserSettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class UserSettingsServiceImpl implements IUserSettingsService {

    private static final String DEFAULT_CURRENCY = "COP";

    private final IUserSettingsRepository userSettingsRepository;
    private final IAccessAccountRepository accessAccountRepository;
    private final IAcademicProgramService academicProgramService;
    private final ICurrencyService currencyService;

    @Override
    public UserSettings createOrUpdateSettings(Long accountId, Long academicProgramId, String currencyCode) {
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

        String effectiveCode = (currencyCode == null || currencyCode.trim().isEmpty())
                ? DEFAULT_CURRENCY
                : currencyCode;
        Currency currency = currencyService.findByCode(effectiveCode);
        AcademicProgram program = academicProgramId != null
                ? academicProgramService.findById(academicProgramId)
                : null;

        UserSettings settings = userSettingsRepository.findById(accountId)
                .orElse(null);

        if (settings == null) {
            settings = UserSettings.builder()
                    .accessAccount(account)
                    .academicProgram(program)
                    .currency(currency)
                    .build();
            account.setUserSettings(settings);
        } else {
            settings.setAcademicProgram(program);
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
    public List<UserSettings> findByAcademicProgram(Long academicProgramId) {
        if (academicProgramId == null) {
            throw new ValidationException("El ID del programa académico no puede ser nulo.");
        }
        return userSettingsRepository.findByAcademicProgramId(academicProgramId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSettings> findByCurrency(String currencyCode) {
        if (currencyCode == null || currencyCode.trim().isEmpty()) {
            throw new ValidationException("La moneda no puede estar vacía.");
        }
        return userSettingsRepository.findByCurrencyCode(currencyCode.trim().toUpperCase());
    }

    @Override
    public UserSettings updateAcademicProgram(Long accountId, Long academicProgramId) {
        UserSettings settings = findByAccountId(accountId);
        if (academicProgramId == null) {
            throw new ValidationException("El ID del nuevo programa académico no puede ser nulo.");
        }
        settings.setAcademicProgram(academicProgramService.findById(academicProgramId));
        return userSettingsRepository.save(settings);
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
