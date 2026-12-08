package com.icesi.service.impl;

import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.service.IAccessAccountService;
import com.icesi.service.IInitialAccountService;
import com.icesi.service.IUserSettingsService;
import com.icesi.service.result.InitialAccountOutcome;
import com.icesi.util.CurrencyCatalog;
import com.icesi.util.EmailPolicy;
import com.icesi.util.PasswordPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class InitialAccountServiceImpl implements IInitialAccountService {

    private static final String ADMIN_ROLE = "ADMIN";
    private static final String USER_ROLE = "USER";
    private static final int MAX_NAME_LENGTH = 150;
    /** BCrypt solo admite 72 bytes. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final IAccessAccountRepository accessAccountRepository;
    private final IAccessAccountService accessAccountService;
    private final IUserSettingsService userSettingsService;

    @Override
    public InitialAccountOutcome ensureInitialAccount(String email, String password, String fullName,
                                                      String currencyCode) {
        if (accessAccountRepository.existsByRoles_Name(ADMIN_ROLE)) {
            if (accessAccountRepository.existsByRoles_NameAndStatus(ADMIN_ROLE, 'A')) {
                return InitialAccountOutcome.ADMIN_EXISTS;
            }
            log.warn("There is an administrator account but none is active. No account was created or changed. "
                    + "Reactivate it from the database console (access_accounts.status = 'A').");
            return InitialAccountOutcome.NO_ACTIVE_ADMIN;
        }

        // Todo se valida antes de llamar a otros servicios: una excepción suya revertiría la transacción.
        List<String> invalid = invalidVariables(email, password, fullName);
        if (!invalid.isEmpty()) {
            log.warn("No administrator account exists and it was not created: missing or invalid {}. "
                    + "The password needs 8 to 72 characters with upper case, lower case and a digit.",
                    String.join(", ", invalid));
            return InitialAccountOutcome.INVALID_VARIABLES;
        }
        if (accessAccountRepository.existsByEmailIgnoreCase(email.trim())) {
            log.warn("ADMIN_EMAIL already belongs to an account, which was left untouched, so no administrator "
                    + "exists. Solve it in the Neon SQL editor and restart: if the account is yours, give it the "
                    + "ADMIN role (insert into access_account_roles) and make sure its status is 'A'; if it is not, "
                    + "change its email and set its status to 'I' in access_accounts. See the README.");
            return InitialAccountOutcome.EMAIL_IN_USE;
        }

        AccessAccount created = accessAccountService.createAdminAccount(
                AccessAccount.builder().email(email).fullName(fullName).build(), password);
        accessAccountService.assignRole(created.getId(), USER_ROLE);
        log.info("Initial account created with the ADMIN and USER roles.");

        if (currencyCode == null || currencyCode.isBlank()) {
            return InitialAccountOutcome.CREATED_WITHOUT_CURRENCY;
        }
        if (!CurrencyCatalog.isSupported(currencyCode)) {
            log.warn("ADMIN_CURRENCY is not a supported ISO 4217 code. The account was created without a base "
                    + "currency; choose it with PUT /rest/me/settings.");
            return InitialAccountOutcome.CREATED_WITHOUT_CURRENCY;
        }
        userSettingsService.chooseCurrency(created.getId(), currencyCode);
        return InitialAccountOutcome.CREATED;
    }

    private List<String> invalidVariables(String email, String password, String fullName) {
        List<String> invalid = new ArrayList<>();
        if (!isValid(() -> EmailPolicy.requireValid(email))) {
            invalid.add("ADMIN_EMAIL");
        }
        if (!isValid(() -> PasswordPolicy.validatePasswordStrength(password))
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            invalid.add("ADMIN_PASSWORD");
        }
        if (fullName == null || fullName.isBlank() || fullName.trim().length() > MAX_NAME_LENGTH) {
            invalid.add("ADMIN_NAME");
        }
        return invalid;
    }

    private static boolean isValid(Runnable rule) {
        try {
            rule.run();
            return true;
        } catch (ValidationException e) {
            return false;
        }
    }
}
