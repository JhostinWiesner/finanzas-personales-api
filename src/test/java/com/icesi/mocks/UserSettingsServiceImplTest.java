package com.icesi.mocks;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Currency;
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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.HashSet;
import java.util.List;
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

    private AccessAccount studentAccount;
    private AccessAccount adminAccount;
    private UserSettings baseSettings;
    private Currency cop;
    private Currency usd;

    @BeforeEach
    void setUp() {
        Role usuarioRole = Role.builder().id(1L).name("USER").build();
        Role adminRole = Role.builder().id(2L).name("ADMIN").build();

        studentAccount = AccessAccount.builder()
                .id(10L)
                .email("estudiante@u.icesi.edu.co")
                .fullName("Estudiante")
                .roles(new HashSet<>(Set.of(usuarioRole)))
                .build();

        adminAccount = AccessAccount.builder()
                .id(20L)
                .email("admin@icesi.edu.co")
                .fullName("Admin")
                .roles(new HashSet<>(Set.of(adminRole)))
                .build();

        cop = Currency.builder().code("COP").name("Peso colombiano").symbol("$").build();
        usd = Currency.builder().code("USD").name("Dólar estadounidense").symbol("US$").build();

        baseSettings = UserSettings.builder()
                .accessAccountId(10L)
                .accessAccount(studentAccount)
                .currency(cop)
                .build();
    }

    @Nested
    @DisplayName("Creación y Actualización de Configuración")
    class CreateOrUpdateTests {

        @Test
        @DisplayName("Crea nueva configuración para cuenta con rol Usuario")
        void testCreateNewSettingsSuccess() {
            when(accessAccountRepository.findById(10L)).thenReturn(Optional.of(studentAccount));
            when(currencyService.findByCodeOrDefault("cop")).thenReturn(cop);
            when(userSettingsRepository.findById(10L)).thenReturn(Optional.empty());
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            UserSettings result = service.createOrUpdateSettings(10L, "cop");

            assertNotNull(result);
            assertEquals(cop, result.getCurrency());
            assertEquals(studentAccount, result.getAccessAccount());
            assertEquals(result, studentAccount.getUserSettings());
            verify(userSettingsRepository).save(any(UserSettings.class));
        }

        @Test
        @DisplayName("Usa COP por defecto cuando la moneda es nula o vacía")
        void testCreateNewSettingsDefaultCurrency() {
            when(accessAccountRepository.findById(10L)).thenReturn(Optional.of(studentAccount));
            when(currencyService.findByCodeOrDefault(null)).thenReturn(cop);
            when(currencyService.findByCodeOrDefault("   ")).thenReturn(cop);
            when(userSettingsRepository.findById(10L)).thenReturn(Optional.empty());
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            assertEquals(cop, service.createOrUpdateSettings(10L, null).getCurrency());
            assertEquals(cop, service.createOrUpdateSettings(10L, "   ").getCurrency());
            verify(currencyService).findByCodeOrDefault(null);
            verify(currencyService).findByCodeOrDefault("   ");
        }

        @Test
        @DisplayName("Actualiza configuración existente")
        void testUpdateExistingSettings() {
            when(accessAccountRepository.findById(10L)).thenReturn(Optional.of(studentAccount));
            when(currencyService.findByCodeOrDefault("USD")).thenReturn(usd);
            when(userSettingsRepository.findById(10L)).thenReturn(Optional.of(baseSettings));
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            UserSettings result = service.createOrUpdateSettings(10L, "USD");

            assertEquals(usd, result.getCurrency());
            verify(userSettingsRepository).save(baseSettings);
        }

        @Test
        @DisplayName("Falla si la moneda no existe")
        void testFailCurrencyNotFound() {
            when(accessAccountRepository.findById(10L)).thenReturn(Optional.of(studentAccount));
            when(currencyService.findByCodeOrDefault("XYZ")).thenThrow(new EntityNotFoundException("Moneda no encontrada."));

            assertThrows(EntityNotFoundException.class, () -> service.createOrUpdateSettings(10L, "XYZ"));
            verify(userSettingsRepository, never()).save(any());
        }

        @Test
        @DisplayName("Falla si la cuenta solo tiene rol ADMIN")
        void testFailAdminAccountCannotHaveSettings() {
            when(accessAccountRepository.findById(20L)).thenReturn(Optional.of(adminAccount));

            assertThrows(ValidationException.class, () -> service.createOrUpdateSettings(20L, "COP"));
            verify(userSettingsRepository, never()).save(any());
        }

        @Test
        @DisplayName("Falla si la cuenta tiene roles nulos")
        void testFailAccountWithNullRoles() {
            adminAccount.setRoles(null);
            when(accessAccountRepository.findById(20L)).thenReturn(Optional.of(adminAccount));

            assertThrows(ValidationException.class, () -> service.createOrUpdateSettings(20L, "COP"));
            verify(userSettingsRepository, never()).save(any());
        }

        @Test
        @DisplayName("Falla si accountId es nulo")
        void testFailNullAccountId() {
            assertThrows(ValidationException.class, () -> service.createOrUpdateSettings(null, "COP"));
        }

        @Test
        @DisplayName("Falla si la cuenta no existe")
        void testFailAccountNotFound() {
            when(accessAccountRepository.findById(99L)).thenReturn(Optional.empty());
            assertThrows(EntityNotFoundException.class, () -> service.createOrUpdateSettings(99L, "COP"));
        }

        @Test
        @DisplayName("Falla si la cuenta solo tiene roles con nombre nulo")
        void testFailAccountWithNullNamedRole() {
            Role nullNamedRole = Role.builder().id(99L).name(null).build();
            AccessAccount accountWithNullRole = AccessAccount.builder()
                    .id(30L)
                    .email("nulo@u.icesi.edu.co")
                    .fullName("Nulo")
                    .roles(new HashSet<>(Set.of(nullNamedRole)))
                    .build();
            when(accessAccountRepository.findById(30L)).thenReturn(Optional.of(accountWithNullRole));
            assertThrows(ValidationException.class, () -> service.createOrUpdateSettings(30L, "COP"));
            verify(userSettingsRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Consultas de Configuración")
    class QueryTests {

        @Test
        @DisplayName("findByAccountId retorna configuración existente")
        void testFindByAccountIdSuccess() {
            when(userSettingsRepository.findById(10L)).thenReturn(Optional.of(baseSettings));

            UserSettings found = service.findByAccountId(10L);
            assertEquals(10L, found.getAccessAccountId());
            assertEquals(cop, found.getCurrency());
        }

        @Test
        @DisplayName("findByAccountId lanza EntityNotFoundException si no existe")
        void testFindByAccountIdNotFound() {
            when(userSettingsRepository.findById(99L)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class, () -> service.findByAccountId(99L));
        }

        @Test
        @DisplayName("findByAccountId lanza ValidationException si id es nulo")
        void testFindByAccountIdNull() {
            assertThrows(ValidationException.class, () -> service.findByAccountId(null));
        }

        @Test
        @DisplayName("findAll retorna configuraciones paginadas")
        void testFindAll() {
            Page<UserSettings> page = new PageImpl<>(List.of(baseSettings));
            when(userSettingsRepository.findAll(any(Pageable.class))).thenReturn(page);

            Page<UserSettings> res1 = service.findAll(PageRequest.of(0, 5));
            assertEquals(1, res1.getTotalElements());

            Page<UserSettings> res2 = service.findAll(null);
            assertEquals(1, res2.getTotalElements());
        }

        @Test
        @DisplayName("findByCurrency retorna configuraciones coincidentes en mayúsculas")
        void testFindByCurrency() {
            when(userSettingsRepository.findByCurrencyCode("COP")).thenReturn(List.of(baseSettings));

            List<UserSettings> list = service.findByCurrency("cop");
            assertEquals(1, list.size());
        }

        @Test
        @DisplayName("findByCurrency falla si parámetro es nulo o vacío")
        void testFindByCurrencyInvalid() {
            assertThrows(ValidationException.class, () -> service.findByCurrency(null));
            assertThrows(ValidationException.class, () -> service.findByCurrency("  "));
        }
    }

    @Nested
    @DisplayName("Modificación Específica y Eliminación")
    class ModificationTests {

        @Test
        @DisplayName("updateCurrency actualiza la moneda")
        void testUpdateCurrencySuccess() {
            when(userSettingsRepository.findById(10L)).thenReturn(Optional.of(baseSettings));
            when(currencyService.findByCode("usd")).thenReturn(usd);
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            UserSettings updated = service.updateCurrency(10L, "usd");
            assertEquals(usd, updated.getCurrency());
        }

        @Test
        @DisplayName("updateCurrency falla si la moneda es nula o vacía")
        void testUpdateCurrencyBlank() {
            when(userSettingsRepository.findById(10L)).thenReturn(Optional.of(baseSettings));

            assertThrows(ValidationException.class, () -> service.updateCurrency(10L, null));
            assertThrows(ValidationException.class, () -> service.updateCurrency(10L, "    "));
        }

        @Test
        @DisplayName("updateCurrency falla si la moneda no existe")
        void testUpdateCurrencyNotFound() {
            when(userSettingsRepository.findById(10L)).thenReturn(Optional.of(baseSettings));
            when(currencyService.findByCode("XYZ")).thenThrow(new EntityNotFoundException("Moneda no encontrada."));

            assertThrows(EntityNotFoundException.class, () -> service.updateCurrency(10L, "XYZ"));
            verify(userSettingsRepository, never()).save(any());
        }

        @Test
        @DisplayName("deleteSettings desenlaza de la cuenta y elimina el registro")
        void testDeleteSettingsSuccess() {
            studentAccount.setUserSettings(baseSettings);
            baseSettings.setAccessAccount(studentAccount);
            when(userSettingsRepository.findById(10L)).thenReturn(Optional.of(baseSettings));

            service.deleteSettings(10L);

            assertNull(studentAccount.getUserSettings());
            verify(userSettingsRepository).delete(baseSettings);
        }

        @Test
        @DisplayName("deleteSettings funciona cuando accessAccount es nulo")
        void testDeleteSettingsWhenAccountNull() {
            baseSettings.setAccessAccount(null);
            when(userSettingsRepository.findById(10L)).thenReturn(Optional.of(baseSettings));

            service.deleteSettings(10L);

            verify(userSettingsRepository).delete(baseSettings);
        }
    }
}
