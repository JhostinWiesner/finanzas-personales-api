package com.icesi.mocks;

import com.icesi.model.AccessAccount;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.service.IAccessAccountService;
import com.icesi.service.IUserSettingsService;
import com.icesi.service.impl.InitialAccountServiceImpl;
import com.icesi.service.result.InitialAccountOutcome;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@DisplayName("Tests para InitialAccountServiceImpl: cuenta inicial")
class InitialAccountServiceImplTest {

    private static final String EMAIL = "owner@example.com";
    private static final String PASSWORD = "Owner12345";
    private static final String NAME = "Owner";

    @Mock
    private IAccessAccountRepository repository;
    @Mock
    private IAccessAccountService accounts;
    @Mock
    private IUserSettingsService settings;
    @InjectMocks
    private InitialAccountServiceImpl service;

    private void accountWillBeCreated() {
        when(accounts.createAdminAccount(any(), eq(PASSWORD)))
                .thenReturn(AccessAccount.builder().id(7L).email(EMAIL).build());
    }

    private static void assertNoSecrets(CapturedOutput output, String password) {
        if (password != null && !password.isBlank()) {
            assertFalse(output.getAll().contains(password), "la contraseña aparece en el registro");
        }
        assertFalse(output.getAll().contains("$2a$"), "un hash aparece en el registro");
        assertFalse(output.getAll().contains(EMAIL), "el correo aparece en el registro");
    }

    @Test
    @DisplayName("CA-08: con un ADMIN activo no crea ni modifica nada, aunque cambien las variables")
    void leavesAnExistingAdminAlone() {
        when(repository.existsByRoles_Name("ADMIN")).thenReturn(true);
        when(repository.existsByRoles_NameAndStatus("ADMIN", 'A')).thenReturn(true);

        assertEquals(InitialAccountOutcome.ADMIN_EXISTS,
                service.ensureInitialAccount("other@example.com", "Another123", "Other", "USD"));

        verifyNoInteractions(accounts, settings);
    }

    @Test
    @DisplayName("CA-08: un ADMIN desactivado también cuenta como existente y se avisa")
    void warnsWhenNoAdminIsActive(CapturedOutput output) {
        when(repository.existsByRoles_Name("ADMIN")).thenReturn(true);

        assertEquals(InitialAccountOutcome.NO_ACTIVE_ADMIN,
                service.ensureInitialAccount(EMAIL, PASSWORD, NAME, null));

        verifyNoInteractions(accounts, settings);
        assertTrue(output.getAll().contains("none is active"));
        assertNoSecrets(output, PASSWORD);
    }

    static Stream<Arguments> invalidVariables() {
        return Stream.of(
                Arguments.of(null, PASSWORD, NAME, "ADMIN_EMAIL"),
                Arguments.of("  ", PASSWORD, NAME, "ADMIN_EMAIL"),
                Arguments.of("not-an-email", PASSWORD, NAME, "ADMIN_EMAIL"),
                Arguments.of(EMAIL, null, NAME, "ADMIN_PASSWORD"),
                Arguments.of(EMAIL, "", NAME, "ADMIN_PASSWORD"),
                Arguments.of(EMAIL, "weakpassword", NAME, "ADMIN_PASSWORD"),
                Arguments.of(EMAIL, "Aa1" + "x".repeat(70), NAME, "ADMIN_PASSWORD"),
                Arguments.of(EMAIL, PASSWORD, null, "ADMIN_NAME"),
                Arguments.of(EMAIL, PASSWORD, "   ", "ADMIN_NAME"),
                Arguments.of(EMAIL, PASSWORD, "n".repeat(151), "ADMIN_NAME"));
    }

    @ParameterizedTest
    @MethodSource("invalidVariables")
    @DisplayName("CA-09 / CA-10: con una variable ausente o inválida no crea nada y dice cuál es")
    void rejectsInvalidVariables(String email, String password, String name, String variable,
                                 CapturedOutput output) {
        assertEquals(InitialAccountOutcome.INVALID_VARIABLES,
                service.ensureInitialAccount(email, password, name, "COP"));

        verifyNoInteractions(accounts, settings);
        assertTrue(output.getAll().contains("missing or invalid " + variable), output.getAll());
        assertNoSecrets(output, password);
    }

    @Test
    @DisplayName("CA-33 / CA-34 / RN-09: si el correo ya existe no toca la cuenta y explica cómo resolverlo en Neon")
    void leavesAnExistingEmailUntouched(CapturedOutput output) {
        when(repository.existsByEmailIgnoreCase("OWNER@example.com")).thenReturn(true);

        assertEquals(InitialAccountOutcome.EMAIL_IN_USE,
                service.ensureInitialAccount(" OWNER@example.com ", PASSWORD, NAME, "COP"));

        verifyNoInteractions(accounts, settings);
        assertTrue(output.getAll().contains("Neon"));
        assertNoSecrets(output, PASSWORD);
    }

    @Test
    @DisplayName("CA-07 / CA-36: crea la cuenta con ADMIN y USER y la moneda indicada")
    void createsTheAccountWithBothRolesAndCurrency(CapturedOutput output) {
        accountWillBeCreated();

        assertEquals(InitialAccountOutcome.CREATED, service.ensureInitialAccount(EMAIL, PASSWORD, NAME, "COP"));

        ArgumentCaptor<AccessAccount> account = ArgumentCaptor.forClass(AccessAccount.class);
        verify(accounts).createAdminAccount(account.capture(), eq(PASSWORD));
        assertEquals(EMAIL, account.getValue().getEmail());
        assertEquals(NAME, account.getValue().getFullName());
        verify(accounts).assignRole(7L, "USER");
        verify(settings).chooseCurrency(7L, "COP");
        assertNoSecrets(output, PASSWORD);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("CA-37: sin ADMIN_CURRENCY la cuenta nace sin moneda y sin aviso")
    void createsWithoutCurrency(String currency, CapturedOutput output) {
        accountWillBeCreated();

        assertEquals(InitialAccountOutcome.CREATED_WITHOUT_CURRENCY,
                service.ensureInitialAccount(EMAIL, PASSWORD, NAME, currency));

        verify(accounts).assignRole(7L, "USER");
        verify(settings, never()).chooseCurrency(any(), any());
        assertFalse(output.getAll().contains("ADMIN_CURRENCY"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"XXX", "pesos", "ZZZ"})
    @DisplayName("CA-38: con una ADMIN_CURRENCY inválida avisa y crea la cuenta sin moneda")
    void warnsAboutAnInvalidCurrency(String currency, CapturedOutput output) {
        accountWillBeCreated();

        assertEquals(InitialAccountOutcome.CREATED_WITHOUT_CURRENCY,
                service.ensureInitialAccount(EMAIL, PASSWORD, NAME, currency));

        verify(settings, never()).chooseCurrency(any(), any());
        assertTrue(output.getAll().contains("ADMIN_CURRENCY"));
    }
}
