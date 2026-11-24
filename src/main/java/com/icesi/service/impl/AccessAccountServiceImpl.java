package com.icesi.service.impl;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.AcademicProgram;
import com.icesi.model.Currency;
import com.icesi.model.Role;
import com.icesi.model.UserSettings;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IRoleRepository;
import com.icesi.repository.IUserSettingsRepository;
import com.icesi.service.IAccessAccountService;
import com.icesi.service.IAcademicProgramService;
import com.icesi.service.ICurrencyService;
import com.icesi.util.BusinessClock;
import com.icesi.util.PasswordPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.criteria.Predicate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional
public class AccessAccountServiceImpl implements IAccessAccountService {

    private static final int MAX_SEARCH_TEXT_LENGTH = 100;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final char LIKE_ESCAPE = '\\';

    private final IAccessAccountRepository accessAccountRepository;
    private final IRoleRepository roleRepository;
    private final IUserSettingsRepository userSettingsRepository;
    private final IAcademicProgramService academicProgramService;
    private final ICurrencyService currencyService;
    private final PasswordEncoder passwordEncoder;
    private final BusinessClock clock;

    @Override
    public AccessAccount registerStudentOrStaff(AccessAccount account, String rawPassword, Long academicProgramId, String currencyCode) {
        if (account == null) {
            throw new ValidationException("La cuenta de acceso no puede ser nula.");
        }
        validateEmail(account.getEmail());
        if (accessAccountRepository.existsByEmail(account.getEmail().trim().toLowerCase())) {
            throw new ConflictException("El correo ya se encuentra registrado: " + account.getEmail());
        }
        if (account.getFullName() == null || account.getFullName().trim().isEmpty()) {
            throw new ValidationException("El nombre completo es obligatorio.");
        }
        PasswordPolicy.validatePasswordStrength(rawPassword);

        account.setEmail(account.getEmail().trim().toLowerCase());
        account.setFullName(account.getFullName().trim());
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        account.setStatus('A');
        if (account.getRegistrationDate() == null) {
            account.setRegistrationDate(clock.today());
        }

        Role userRole = roleRepository.findByName("USER")
                .orElseThrow(() -> new EntityNotFoundException("Rol 'USER' no encontrado en el sistema."));

        if (account.getRoles() == null) {
            account.setRoles(new HashSet<>());
        }
        account.getRoles().add(userRole);
        enforceAtLeastOneRole(account);

        Currency currency = currencyService.findByCodeOrDefault(currencyCode);
        AcademicProgram academicProgram = academicProgramId != null
                ? academicProgramService.findById(academicProgramId)
                : null;

        AccessAccount savedAccount = accessAccountRepository.save(account);

        UserSettings settings = UserSettings.builder()
                .accessAccount(savedAccount)
                .academicProgram(academicProgram)
                .currency(currency)
                .build();

        userSettingsRepository.save(settings);
        savedAccount.setUserSettings(settings);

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
        PasswordPolicy.validatePasswordStrength(rawPassword);

        account.setEmail(account.getEmail().trim().toLowerCase());
        account.setFullName(account.getFullName().trim());
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        account.setStatus('A');
        if (account.getRegistrationDate() == null) {
            account.setRegistrationDate(clock.today());
        }

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow(() -> new EntityNotFoundException("Rol 'ADMIN' no encontrado en el sistema."));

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
            throw new ValidationException("El correo no puede estar vacio.");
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
    public Page<AccessAccount> search(String text, String roleName, String status, Pageable pageable) {
        String pattern = toLikePattern(text);
        String resolvedRole = resolveRoleName(roleName);
        Character state = parseStatus(status);

        Specification<AccessAccount> filters = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (pattern != null) {
                predicates.add(builder.or(
                        builder.like(builder.lower(root.<String>get("fullName")), pattern, LIKE_ESCAPE),
                        builder.like(builder.lower(root.<String>get("email")), pattern, LIKE_ESCAPE)));
            }
            if (resolvedRole != null) {
                predicates.add(builder.equal(root.join("roles").<String>get("name"), resolvedRole));
            }
            if (state != null) {
                predicates.add(builder.equal(root.<Character>get("status"), state));
            }
            return builder.and(predicates.toArray(new Predicate[0]));
        };

        boolean paged = pageable != null && pageable.isPaged();
        int page = paged ? Math.max(0, pageable.getPageNumber()) : 0;
        int size = paged ? pageable.getPageSize() : DEFAULT_PAGE_SIZE;
        Sort order = Sort.by(Sort.Direction.ASC, "fullName").and(Sort.by(Sort.Direction.ASC, "id"));
        return accessAccountRepository.findAll(filters, PageRequest.of(page, size, order));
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
            throw new ValidationException("El nombre del rol no puede estar vacio.");
        }
        return accessAccountRepository.findByRoles_Name(roleName.trim());
    }

    @Override
    public AccessAccount updateAccount(Long id, AccessAccount accountDetails) {
        AccessAccount existing = findById(id);
        if (accountDetails == null) {
            throw new ValidationException("Los datos de actualizacion no pueden ser nulos.");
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
    public AccessAccount updateProfile(Long id, String fullName, String photo) {
        AccessAccount existing = findById(id);
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new ValidationException("El nombre completo es obligatorio.");
        }
        existing.setFullName(fullName.trim());
        existing.setPhoto(photo == null || photo.trim().isEmpty() ? null : photo.trim());
        return accessAccountRepository.save(existing);
    }

    @Override
    public void changePassword(Long id, String oldPassword, String newPassword) {
        AccessAccount account = findById(id);
        if (oldPassword == null || oldPassword.trim().isEmpty()) {
            throw new ValidationException("La contrasena actual no puede estar vacia.");
        }
        if (!passwordEncoder.matches(oldPassword, account.getPasswordHash())) {
            throw new ValidationException("La contrasena actual es incorrecta.");
        }
        PasswordPolicy.validatePasswordStrength(newPassword);
        if (passwordEncoder.matches(newPassword, account.getPasswordHash())) {
            throw new ValidationException("La nueva contrasena debe ser diferente a la anterior.");
        }
        account.setPasswordHash(passwordEncoder.encode(newPassword));
        accessAccountRepository.save(account);
    }

    @Override
    public void resetPassword(Long id, String newPassword) {
        AccessAccount account = findById(id);
        PasswordPolicy.validatePasswordStrength(newPassword);
        account.setPasswordHash(passwordEncoder.encode(newPassword));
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
            throw new ValidationException("El nombre del rol no puede estar vacio.");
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
            throw new ValidationException("El nombre del rol no puede estar vacio.");
        }

        if (account.getRoles() == null || account.getRoles().size() <= 1) {
            throw new ValidationException("Evite usuarios sin Rol: un usuario debe tener al menos un rol asignado.");
        }

        Role roleToRemove = account.getRoles().stream()
                .filter(r -> r.getName() != null && r.getName().equalsIgnoreCase(roleName.trim()))
                .findFirst()
                .orElseThrow(() -> new ValidationException("El usuario no tiene asignado el rol '" + roleName + "'."));

        account.getRoles().remove(roleToRemove);

        if ("USER".equalsIgnoreCase(roleToRemove.getName()) && account.getUserSettings() != null) {
            userSettingsRepository.delete(account.getUserSettings());
            account.setUserSettings(null);
        }

        enforceAtLeastOneRole(account);

        return accessAccountRepository.save(account);
    }

    @Override
    public void deleteAccount(Long id) {
        AccessAccount account = findById(id);
        accessAccountRepository.delete(account);
    }

    /** Patron LIKE "contiene" en minusculas, o null si no hay texto. Los comodines del texto se escapan. */
    private String toLikePattern(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        if (trimmed.length() > MAX_SEARCH_TEXT_LENGTH) {
            trimmed = trimmed.substring(0, MAX_SEARCH_TEXT_LENGTH).trim();
        }
        if (trimmed.isEmpty()) {
            return null;
        }
        String escaped = trimmed.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    /** Nombre del rol existente que coincide con el filtro, o null si esta vacio o no existe. */
    private String resolveRoleName(String roleName) {
        if (roleName == null || roleName.trim().isEmpty()) {
            return null;
        }
        return roleRepository.findByName(roleName.trim()).map(Role::getName).orElse(null);
    }

    /** 'A' o 'I' (sin distinguir mayusculas), o null si el filtro esta vacio o es invalido. */
    private Character parseStatus(String status) {
        if (status == null) {
            return null;
        }
        String value = status.trim().toUpperCase(Locale.ROOT);
        return value.equals("A") || value.equals("I") ? value.charAt(0) : null;
    }

    void validateEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new ValidationException("El correo electronico es obligatorio.");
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
