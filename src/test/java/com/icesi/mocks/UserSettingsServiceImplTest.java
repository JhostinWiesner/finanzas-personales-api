package com.icesi.mocks;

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
import com.icesi.service.impl.UserSettingsServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para UserSettingsServiceImpl")
class UserSettingsServiceImplTest {

    @Mock
    private IUserSettingsRepository userSettingsRepository;

    @Mock
    private IAccessAccountRepository accessAccountRepository;

    @Mock
    private ICurrencyService currencyService;

    @InjectMocks
    private UserSettingsServiceImpl service;

    private Currency usd;

    @BeforeEach
    void setUp() {
        usd = Currency.builder().code("USD").name("Dólar estadounidense").symbol("US$").build();
    }

    private static Role role(String name, String... permissions) {
        Set<Permission> granted = new HashSet<>();
        for (int i = 0; i < permissions.length; i++) {
            granted.add(Permission.builder().id((long) i + 1).name(permissions[i]).build());
        }
        long id = name == null ? 99L : name.hashCode();
        return Role.builder().id(id).name(name).permissions(granted).build();
    }

    private AccessAccount account(Role... roles) {
        AccessAccount account = AccessAccount.builder()
                .id(10L).email("persona@example.com").fullName("Persona")
                .roles(new HashSet<>(Set.of(roles)))
                .build();
        when(accessAccountRepository.findById(10L)).thenReturn(Optional.of(account));
        return account;
    }

    private void expectSave() {
        when(currencyService.findByCode("usd")).thenReturn(usd);
        when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Nested
    @DisplayName("Elegir la moneda base")
    class ChooseCurrencyTests {

        @Test
        @DisplayName("CA-24 / RN-08: una cuenta USER sin moneda la fija")
        void userChoosesCurrency() {
            AccessAccount account = account(role("USER"));
            expectSave();

            UserSettings result = service.chooseCurrency(10L, "usd");

            assertEquals(usd, result.getCurrency());
            assertSame(account, result.getAccessAccount());
            assertSame(result, account.getUserSettings());
        }

        @ParameterizedTest
        @ValueSource(strings = {"FINANCE_READ", "FINANCE_WRITE", "SAVINGS_MANAGE"})
        @DisplayName("CA-36 / RN-11: un rol propio con un permiso financiero también permite elegirla")
        void customFinanceRoleChoosesCurrency(String permission) {
            account(role("CONTADOR", permission));
            expectSave();

            assertEquals(usd, service.chooseCurrency(10L, "usd").getCurrency());
        }

        @Test
        @DisplayName("CA-11 / RN-08: si ya tiene moneda responde conflicto y no guarda nada")
        void alreadyChosen() {
            account(role("USER"));
            when(userSettingsRepository.existsById(10L)).thenReturn(true);

            ConflictException ex = assertThrows(ConflictException.class, () -> service.chooseCurrency(10L, "usd"));

            assertEquals("La moneda base ya está definida y no se puede cambiar.", ex.getMessage());
            verify(userSettingsRepository, never()).save(any());
            verifyNoInteractions(currencyService);
        }

        @Test
        @DisplayName("CA-26: una cuenta sin rol USER ni permisos financieros no puede elegirla")
        void accountWithoutFinances() {
            account(role("ADMIN", "USER_READ", "CATALOG_ADMIN"), role(null));

            ValidationException ex = assertThrows(ValidationException.class, () -> service.chooseCurrency(10L, "usd"));

            assertTrue(ex.getMessage().contains("funciones financieras"));
            verify(userSettingsRepository, never()).save(any());
        }

        @Test
        @DisplayName("CA-26: una cuenta con roles nulos no puede elegirla")
        void accountWithNullRoles() {
            account().setRoles(null);

            assertThrows(ValidationException.class, () -> service.chooseCurrency(10L, "usd"));
            verify(userSettingsRepository, never()).save(any());
        }

        @Test
        @DisplayName("CA-25: una moneda inexistente no guarda nada")
        void unknownCurrency() {
            account(role("USER"));
            when(currencyService.findByCode("XYZ")).thenThrow(new EntityNotFoundException("Moneda no encontrada."));

            assertThrows(EntityNotFoundException.class, () -> service.chooseCurrency(10L, "XYZ"));
            verify(userSettingsRepository, never()).save(any());
        }

        @Test
        @DisplayName("Falla si accountId es nulo")
        void nullAccountId() {
            assertThrows(ValidationException.class, () -> service.chooseCurrency(null, "usd"));
        }

        @Test
        @DisplayName("Falla si la cuenta no existe")
        void accountNotFound() {
            when(accessAccountRepository.findById(99L)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class, () -> service.chooseCurrency(99L, "usd"));
        }
    }

    @Nested
    @DisplayName("Consulta de configuración")
    class QueryTests {

        @Test
        @DisplayName("findByAccountId retorna la configuración existente")
        void found() {
            UserSettings settings = UserSettings.builder().accessAccountId(10L).currency(usd).build();
            when(userSettingsRepository.findById(10L)).thenReturn(Optional.of(settings));

            assertSame(settings, service.findByAccountId(10L));
        }

        @Test
        @DisplayName("findByAccountId lanza EntityNotFoundException si no existe")
        void notFound() {
            when(userSettingsRepository.findById(99L)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class, () -> service.findByAccountId(99L));
        }

        @Test
        @DisplayName("findByAccountId lanza ValidationException si el id es nulo")
        void nullId() {
            assertThrows(ValidationException.class, () -> service.findByAccountId(null));
        }
    }
}
