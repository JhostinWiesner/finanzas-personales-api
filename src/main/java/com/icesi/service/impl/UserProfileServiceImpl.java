package com.icesi.service.impl;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.UserProfile;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IUserProfileRepository;
import com.icesi.service.IUserProfileService;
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
public class UserProfileServiceImpl implements IUserProfileService {

    private final IUserProfileRepository userProfileRepository;
    private final IAccessAccountRepository accessAccountRepository;

    @Override
    public UserProfile createOrUpdateProfile(Long accountId, String academicProgram, String currency) {
        if (accountId == null) {
            throw new ValidationException("El ID de la cuenta no puede ser nulo.");
        }

        AccessAccount account = accessAccountRepository.findById(accountId)
                .orElseThrow(() -> new EntityNotFoundException("Cuenta de acceso con ID " + accountId + " no encontrada."));

        boolean hasUsuarioRole = account.getRoles() != null && account.getRoles().stream()
                .anyMatch(r -> r.getName() != null && "Usuario".equalsIgnoreCase(r.getName()));

        if (!hasUsuarioRole) {
            throw new ValidationException("Solo las cuentas con rol 'Usuario' pueden tener un perfil de usuario.");
        }

        if (currency == null || currency.trim().isEmpty()) {
            throw new ValidationException("La moneda es obligatoria.");
        }
        String cleanCurrency = currency.trim().toUpperCase();
        if (cleanCurrency.length() > 10) {
            throw new ValidationException("El c\u00f3digo de la moneda no puede superar 10 caracteres.");
        }

        String cleanProgram = (academicProgram != null && !academicProgram.trim().isEmpty())
                ? academicProgram.trim()
                : null;

        UserProfile profile = userProfileRepository.findById(accountId)
                .orElse(null);

        if (profile == null) {
            profile = UserProfile.builder()
                    .accessAccount(account)
                    .accessAccountId(account.getId())
                    .academicProgram(cleanProgram)
                    .currency(cleanCurrency)
                    .build();
            account.setUserProfile(profile);
        } else {
            profile.setAcademicProgram(cleanProgram);
            profile.setCurrency(cleanCurrency);
        }

        return userProfileRepository.save(profile);
    }

    @Override
    @Transactional(readOnly = true)
    public UserProfile findByAccountId(Long accountId) {
        if (accountId == null) {
            throw new ValidationException("El ID de la cuenta no puede ser nulo.");
        }
        return userProfileRepository.findById(accountId)
                .orElseThrow(() -> new EntityNotFoundException("Perfil de usuario con ID de cuenta " + accountId + " no encontrado."));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UserProfile> findAll(Pageable pageable) {
        Pageable effectivePageable = pageable != null ? pageable : PageRequest.of(0, 10);
        return userProfileRepository.findAll(effectivePageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserProfile> findByAcademicProgram(String academicProgram) {
        if (academicProgram == null || academicProgram.trim().isEmpty()) {
            throw new ValidationException("El programa acad\u00e9mico no puede estar vac\u00edo.");
        }
        return userProfileRepository.findByAcademicProgram(academicProgram.trim());
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserProfile> findByCurrency(String currency) {
        if (currency == null || currency.trim().isEmpty()) {
            throw new ValidationException("La moneda no puede estar vac\u00eda.");
        }
        return userProfileRepository.findByCurrency(currency.trim().toUpperCase());
    }

    @Override
    public UserProfile updateAcademicProgram(Long accountId, String newAcademicProgram) {
        UserProfile profile = findByAccountId(accountId);
        if (newAcademicProgram == null || newAcademicProgram.trim().isEmpty()) {
            throw new ValidationException("El nuevo programa acad\u00e9mico no puede estar vac\u00edo.");
        }
        profile.setAcademicProgram(newAcademicProgram.trim());
        return userProfileRepository.save(profile);
    }

    @Override
    public UserProfile updateCurrency(Long accountId, String newCurrency) {
        UserProfile profile = findByAccountId(accountId);
        if (newCurrency == null || newCurrency.trim().isEmpty()) {
            throw new ValidationException("La nueva moneda no puede estar vac\u00eda.");
        }
        String cleanCurrency = newCurrency.trim().toUpperCase();
        if (cleanCurrency.length() > 10) {
            throw new ValidationException("El c\u00f3digo de la moneda no puede superar 10 caracteres.");
        }
        profile.setCurrency(cleanCurrency);
        return userProfileRepository.save(profile);
    }

    @Override
    public void deleteProfile(Long accountId) {
        UserProfile profile = findByAccountId(accountId);
        if (profile.getAccessAccount() != null) {
            profile.getAccessAccount().setUserProfile(null);
        }
        userProfileRepository.delete(profile);
    }
}
