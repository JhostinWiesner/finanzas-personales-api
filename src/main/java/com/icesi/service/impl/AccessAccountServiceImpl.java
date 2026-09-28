package com.icesi.service.impl;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import com.icesi.model.UserProfile;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IRoleRepository;
import com.icesi.repository.IUserProfileRepository;
import com.icesi.service.IAccessAccountService;
import com.icesi.util.PasswordHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class AccessAccountServiceImpl implements IAccessAccountService {

    private final IAccessAccountRepository accessAccountRepository;
    private final IRoleRepository roleRepository;
    private final IUserProfileRepository userProfileRepository;

    @Override
    public AccessAccount registerStudentOrStaff(AccessAccount account, String rawPassword, String academicProgram, String currency) {
        if (account == null) {
            throw new ValidationException("La cuenta de acceso no puede ser nula.");
        }
        validateEmail(account.getEmail());
        if (accessAccountRepository.existsByEmail(account.getEmail().trim().toLowerCase())) {
            throw new ValidationException("El correo ya se encuentra registrado: " + account.getEmail());
        }
        if (account.getFullName() == null || account.getFullName().trim().isEmpty()) {
            throw new ValidationException("El nombre completo es obligatorio.");
        }
        PasswordHasher.validatePasswordStrength(rawPassword);

        account.setEmail(account.getEmail().trim().toLowerCase());
        account.setFullName(account.getFullName().trim());
        account.setPasswordHash(PasswordHasher.hash(rawPassword));
        account.setStatus('A');
        if (account.getRegistrationDate() == null) {
            account.setRegistrationDate(LocalDate.now());
        }

        Role userRole = roleRepository.findByName("Usuario")
                .orElseThrow(() -> new EntityNotFoundException("Rol 'Usuario' no encontrado en el sistema."));

        if (account.getRoles() == null) {
            account.setRoles(new HashSet<>());
        }
        account.getRoles().add(userRole);
        enforceAtLeastOneRole(account);

        AccessAccount savedAccount = accessAccountRepository.save(account);

        String effectiveCurrency = (currency == null || currency.trim().isEmpty()) ? "COP" : currency.trim().toUpperCase();
        if (effectiveCurrency.length() > 10) {
            throw new ValidationException("El c\u00f3digo de la moneda no puede superar 10 caracteres.");
        }

        UserProfile profile = UserProfile.builder()
                .accessAccount(savedAccount)
                .accessAccountId(savedAccount.getId())
                .academicProgram(academicProgram != null ? academicProgram.trim() : null)
                .currency(effectiveCurrency)
                .build();

        userProfileRepository.save(profile);
        savedAccount.setUserProfile(profile);

        return savedAccount;
    }

    @Override
    public AccessAccount createAdminAccount(AccessAccount account, String rawPassword) {
        if (account == null) {
            throw new ValidationException("La cuenta de acceso no puede ser nula.");
        }
        validateEmail(account.getEmail());
        if (accessAccountRepository.existsByEmail(account.getEmail().trim().toLowerCase())) {
            throw new ValidationException("El correo ya se encuentra registrado: " + account.getEmail());
        }
        if (account.getFullName() == null || account.getFullName().trim().isEmpty()) {
            throw new ValidationException("El nombre completo es obligatorio.");
        }
        PasswordHasher.validatePasswordStrength(rawPassword);

        account.setEmail(account.getEmail().trim().toLowerCase());
        account.setFullName(account.getFullName().trim());
        account.setPasswordHash(PasswordHasher.hash(rawPassword));
        account.setStatus('A');
        if (account.getRegistrationDate() == null) {
            account.setRegistrationDate(LocalDate.now());
        }

        Role adminRole = roleRepository.findByName("Administrador")
                .orElseThrow(() -> new EntityNotFoundException("Rol 'Administrador' no encontrado en el sistema."));

        if (account.getRoles() == null) {
            account.setRoles(new HashSet<>());
        }
        account.getRoles().add(adminRole);
        enforceAtLeastOneRole(account);

        return accessAccountRepository.save(account);
    }

    @Override
    @Transactional(readOnly = true)
    public AccessAccount findById(Long id) {
        if (id == null) {
            throw new ValidationException("El ID no puede ser nulo.");
        }
        return accessAccountRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Cuenta de acceso con ID " + id + " no encontrada."));
    }

    @Override
    @Transactional(readOnly = true)
    public AccessAccount findByEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new ValidationException("El correo no puede estar vac\u00edo.");
        }
        return accessAccountRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new EntityNotFoundException("Cuenta de acceso con correo " + email + " no encontrada."));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AccessAccount> findAll(Pageable pageable) {
        Pageable effectivePageable = pageable != null ? pageable : PageRequest.of(0, 10);
        return accessAccountRepository.findAll(effectivePageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccessAccount> findByStatus(Character status) {
        if (status == null || (status != 'A' && status != 'I')) {
            throw new ValidationException("El estado debe ser 'A' (Activo) o 'I' (Inactivo).");
        }
        return accessAccountRepository.findByStatus(status);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccessAccount> findByRoleName(String roleName) {
        if (roleName == null || roleName.trim().isEmpty()) {
            throw new ValidationException("El nombre del rol no puede estar vac\u00edo.");
        }
        return accessAccountRepository.findByRoles_Name(roleName.trim());
    }

    @Override
    public AccessAccount updateAccount(Long id, AccessAccount accountDetails) {
        AccessAccount existing = findById(id);
        if (accountDetails == null) {
            throw new ValidationException("Los datos de actualizaci\u00f3n no pueden ser nulos.");
        }

        if (accountDetails.getEmail() != null && !accountDetails.getEmail().trim().isEmpty()) {
            String newEmail = accountDetails.getEmail().trim().toLowerCase();
            if (!newEmail.equalsIgnoreCase(existing.getEmail())) {
                validateEmail(newEmail);
                if (accessAccountRepository.existsByEmail(newEmail)) {
                    throw new ValidationException("El correo ya se encuentra en uso: " + newEmail);
                }
                existing.setEmail(newEmail);
            }
        }

        if (accountDetails.getFullName() != null && !accountDetails.getFullName().trim().isEmpty()) {
            existing.setFullName(accountDetails.getFullName().trim());
        }

        if (accountDetails.getPhoto() != null) {
            existing.setPhoto(accountDetails.getPhoto());
        }

        return accessAccountRepository.save(existing);
    }

    @Override
    public void changePassword(Long id, String oldPassword, String newPassword) {
        AccessAccount account = findById(id);
        if (oldPassword == null || oldPassword.trim().isEmpty()) {
            throw new ValidationException("La contrase\u00f1a actual no puede estar vac\u00eda.");
        }
        if (!PasswordHasher.matches(oldPassword, account.getPasswordHash())) {
            throw new ValidationException("La contrase\u00f1a actual es incorrecta.");
        }
        PasswordHasher.validatePasswordStrength(newPassword);
        if (PasswordHasher.matches(newPassword, account.getPasswordHash())) {
            throw new ValidationException("La nueva contrase\u00f1a debe ser diferente a la anterior.");
        }

        account.setPasswordHash(PasswordHasher.hash(newPassword));
        accessAccountRepository.save(account);
    }

    @Override
    public void activateAccount(Long id) {
        AccessAccount account = findById(id);
        account.setStatus('A');
        accessAccountRepository.save(account);
    }

    @Override
    public void deactivateAccount(Long id) {
        AccessAccount account = findById(id);
        account.setStatus('I');
        accessAccountRepository.save(account);
    }

    @Override
    public AccessAccount assignRole(Long accountId, String roleName) {
        AccessAccount account = findById(accountId);
        if (roleName == null || roleName.trim().isEmpty()) {
            throw new ValidationException("El nombre del rol no puede estar vac\u00edo.");
        }

        Role role = roleRepository.findByName(roleName.trim())
                .orElseThrow(() -> new EntityNotFoundException("Rol '" + roleName + "' no encontrado en el sistema."));

        if (account.getRoles() == null) {
            account.setRoles(new HashSet<>());
        }
        account.getRoles().add(role);

        return accessAccountRepository.save(account);
    }

    @Override
    public AccessAccount removeRole(Long accountId, String roleName) {
        AccessAccount account = findById(accountId);
        if (roleName == null || roleName.trim().isEmpty()) {
            throw new ValidationException("El nombre del rol no puede estar vac\u00edo.");
        }

        if (account.getRoles() == null || account.getRoles().size() <= 1) {
            throw new ValidationException("Evite usuarios sin Rol: un usuario debe tener al menos un rol asignado.");
        }

        Role roleToRemove = account.getRoles().stream()
                .filter(r -> r.getName() != null && r.getName().equalsIgnoreCase(roleName.trim()))
                .findFirst()
                .orElseThrow(() -> new ValidationException("El usuario no tiene asignado el rol '" + roleName + "'."));

        account.getRoles().remove(roleToRemove);

        if ("Usuario".equalsIgnoreCase(roleToRemove.getName()) && account.getUserProfile() != null) {
            userProfileRepository.delete(account.getUserProfile());
            account.setUserProfile(null);
        }

        enforceAtLeastOneRole(account);

        return accessAccountRepository.save(account);
    }

    @Override
    public void deleteAccount(Long id) {
        AccessAccount account = findById(id);
        accessAccountRepository.delete(account);
    }

    void validateEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new ValidationException("El correo electr\u00f3nico es obligatorio.");
        }
        String lower = email.trim().toLowerCase();
        if (!lower.contains("@") || !(lower.endsWith("@u.icesi.edu.co") || lower.endsWith("@icesi.edu.co"))) {
            throw new ValidationException("El correo institucional debe pertenecer al dominio @u.icesi.edu.co o @icesi.edu.co.");
        }
    }

    void enforceAtLeastOneRole(AccessAccount account) {
        if (account.getRoles() == null || account.getRoles().isEmpty()) {
            throw new ValidationException("Evite usuarios sin Rol: un usuario debe tener al menos un rol asignado.");
        }
    }
}
