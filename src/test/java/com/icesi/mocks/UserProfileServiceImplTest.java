package com.icesi.mocks;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import com.icesi.model.UserProfile;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IUserProfileRepository;
import com.icesi.service.impl.UserProfileServiceImpl;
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
@DisplayName("Tests para UserProfileServiceImpl")
class UserProfileServiceImplTest {

    @Mock
    private IUserProfileRepository userProfileRepository;

    @Mock
    private IAccessAccountRepository accessAccountRepository;

    @InjectMocks
    private UserProfileServiceImpl service;

    private AccessAccount studentAccount;
    private AccessAccount adminAccount;
    private UserProfile baseProfile;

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

        baseProfile = UserProfile.builder()
                .accessAccountId(10L)
                .accessAccount(studentAccount)
                .academicProgram("Ingeniería Telemática")
                .currency("COP")
                .build();
    }

    @Nested
    @DisplayName("Creación y Actualización de Perfiles")
    class CreateOrUpdateTests {

        @Test
        @DisplayName("Crea nuevo perfil para cuenta con rol Usuario y programa académico")
        void testCreateNewProfileSuccess() {
            when(accessAccountRepository.findById(10L)).thenReturn(Optional.of(studentAccount));
            when(userProfileRepository.findById(10L)).thenReturn(Optional.empty());
            when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(i -> i.getArgument(0));

            UserProfile result = service.createOrUpdateProfile(10L, "Ingeniería de Sistemas", "cop");

            assertNotNull(result);
            assertEquals(10L, result.getAccessAccount().getId());
            assertEquals("COP", result.getCurrency());
            assertEquals("Ingeniería de Sistemas", result.getAcademicProgram());
            assertEquals(studentAccount, result.getAccessAccount());
            verify(userProfileRepository).save(any(UserProfile.class));
        }

        @Test
        @DisplayName("Crea nuevo perfil con programa académico nulo o en blanco")
        void testCreateNewProfileNullOrBlankProgram() {
            when(accessAccountRepository.findById(10L)).thenReturn(Optional.of(studentAccount));
            when(userProfileRepository.findById(10L)).thenReturn(Optional.empty());
            when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(i -> i.getArgument(0));

            UserProfile res1 = service.createOrUpdateProfile(10L, null, "COP");
            assertNull(res1.getAcademicProgram());

            UserProfile res2 = service.createOrUpdateProfile(10L, "   ", "COP");
            assertNull(res2.getAcademicProgram());
        }

        @Test
        @DisplayName("Actualiza perfil existente")
        void testUpdateExistingProfile() {
            when(accessAccountRepository.findById(10L)).thenReturn(Optional.of(studentAccount));
            when(userProfileRepository.findById(10L)).thenReturn(Optional.of(baseProfile));
            when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(i -> i.getArgument(0));

            UserProfile result = service.createOrUpdateProfile(10L, "Diseño de Medios Interactivos", "USD");

            assertEquals("Diseño de Medios Interactivos", result.getAcademicProgram());
            assertEquals("USD", result.getCurrency());
            verify(userProfileRepository).save(baseProfile);
        }

        @Test
        @DisplayName("Falla si la cuenta solo tiene rol ADMIN")
        void testFailAdminAccountCannotHaveProfile() {
            when(accessAccountRepository.findById(20L)).thenReturn(Optional.of(adminAccount));

            assertThrows(ValidationException.class,
                    () -> service.createOrUpdateProfile(20L, "Sistemas", "COP"));
            verify(userProfileRepository, never()).save(any());
        }

        @Test
        @DisplayName("Falla si la cuenta tiene roles nulos")
        void testFailAccountWithNullRoles() {
            adminAccount.setRoles(null);
            when(accessAccountRepository.findById(20L)).thenReturn(Optional.of(adminAccount));

            assertThrows(ValidationException.class,
                    () -> service.createOrUpdateProfile(20L, "Sistemas", "COP"));
            verify(userProfileRepository, never()).save(any());
        }

        @Test
        @DisplayName("Falla si accountId es nulo")
        void testFailNullAccountId() {
            assertThrows(ValidationException.class, () -> service.createOrUpdateProfile(null, "Sistemas", "COP"));
        }

        @Test
        @DisplayName("Falla si la cuenta no existe")
        void testFailAccountNotFound() {
            when(accessAccountRepository.findById(99L)).thenReturn(Optional.empty());
            assertThrows(EntityNotFoundException.class, () -> service.createOrUpdateProfile(99L, "Sistemas", "COP"));
        }

        @Test
        @DisplayName("Falla si la moneda es nula o vacía")
        void testFailNullOrEmptyCurrency() {
            when(accessAccountRepository.findById(10L)).thenReturn(Optional.of(studentAccount));

            assertThrows(ValidationException.class, () -> service.createOrUpdateProfile(10L, "Sistemas", null));
            assertThrows(ValidationException.class, () -> service.createOrUpdateProfile(10L, "Sistemas", "   "));
        }

        @Test
        @DisplayName("Falla si la moneda excede 10 caracteres")
        void testFailCurrencyLength() {
            when(accessAccountRepository.findById(10L)).thenReturn(Optional.of(studentAccount));

            assertThrows(ValidationException.class, () -> service.createOrUpdateProfile(10L, "Sistemas", "VERYLONGCURRENCY"));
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
            assertThrows(ValidationException.class,
                    () -> service.createOrUpdateProfile(30L, "Sistemas", "COP"));
            verify(userProfileRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Consultas de Perfiles")
    class QueryTests {

        @Test
        @DisplayName("findByAccountId retorna perfil existente")
        void testFindByAccountIdSuccess() {
            when(userProfileRepository.findById(10L)).thenReturn(Optional.of(baseProfile));

            UserProfile found = service.findByAccountId(10L);
            assertEquals(10L, found.getAccessAccountId());
            assertEquals("COP", found.getCurrency());
        }

        @Test
        @DisplayName("findByAccountId lanza EntityNotFoundException si no existe")
        void testFindByAccountIdNotFound() {
            when(userProfileRepository.findById(99L)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class, () -> service.findByAccountId(99L));
        }

        @Test
        @DisplayName("findByAccountId lanza ValidationException si id es nulo")
        void testFindByAccountIdNull() {
            assertThrows(ValidationException.class, () -> service.findByAccountId(null));
        }

        @Test
        @DisplayName("findAll retorna perfiles paginados")
        void testFindAll() {
            Page<UserProfile> page = new PageImpl<>(List.of(baseProfile));
            when(userProfileRepository.findAll(any(Pageable.class))).thenReturn(page);

            Page<UserProfile> res1 = service.findAll(PageRequest.of(0, 5));
            assertEquals(1, res1.getTotalElements());

            Page<UserProfile> res2 = service.findAll(null);
            assertEquals(1, res2.getTotalElements());
        }

        @Test
        @DisplayName("findByAcademicProgram retorna perfiles coincidentes")
        void testFindByAcademicProgram() {
            when(userProfileRepository.findByAcademicProgram("Ingeniería Telemática")).thenReturn(List.of(baseProfile));

            List<UserProfile> list = service.findByAcademicProgram("Ingeniería Telemática");
            assertEquals(1, list.size());
        }

        @Test
        @DisplayName("findByAcademicProgram falla si parámetro es nulo o vacío")
        void testFindByAcademicProgramInvalid() {
            assertThrows(ValidationException.class, () -> service.findByAcademicProgram(null));
            assertThrows(ValidationException.class, () -> service.findByAcademicProgram("   "));
        }

        @Test
        @DisplayName("findByCurrency retorna perfiles coincidentes en mayúsculas")
        void testFindByCurrency() {
            when(userProfileRepository.findByCurrency("COP")).thenReturn(List.of(baseProfile));

            List<UserProfile> list = service.findByCurrency("cop");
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
        @DisplayName("updateAcademicProgram actualiza el programa")
        void testUpdateAcademicProgramSuccess() {
            when(userProfileRepository.findById(10L)).thenReturn(Optional.of(baseProfile));
            when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(i -> i.getArgument(0));

            UserProfile updated = service.updateAcademicProgram(10L, "Medicina");
            assertEquals("Medicina", updated.getAcademicProgram());
        }

        @Test
        @DisplayName("updateAcademicProgram falla con programa vacío")
        void testUpdateAcademicProgramFailures() {
            when(userProfileRepository.findById(10L)).thenReturn(Optional.of(baseProfile));

            assertThrows(ValidationException.class, () -> service.updateAcademicProgram(10L, null));
            assertThrows(ValidationException.class, () -> service.updateAcademicProgram(10L, "   "));
        }

        @Test
        @DisplayName("updateCurrency actualiza la moneda")
        void testUpdateCurrencySuccess() {
            when(userProfileRepository.findById(10L)).thenReturn(Optional.of(baseProfile));
            when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(i -> i.getArgument(0));

            UserProfile updated = service.updateCurrency(10L, "eur");
            assertEquals("EUR", updated.getCurrency());
        }

        @Test
        @DisplayName("updateCurrency falla si la moneda es vacía o muy larga")
        void testUpdateCurrencyFailures() {
            when(userProfileRepository.findById(10L)).thenReturn(Optional.of(baseProfile));

            assertThrows(ValidationException.class, () -> service.updateCurrency(10L, null));
            assertThrows(ValidationException.class, () -> service.updateCurrency(10L, "    "));
            assertThrows(ValidationException.class, () -> service.updateCurrency(10L, "VERYLONGCURRENCY"));
        }

        @Test
        @DisplayName("deleteProfile desenlaza de la cuenta y elimina el registro")
        void testDeleteProfileSuccess() {
            studentAccount.setUserProfile(baseProfile);
            baseProfile.setAccessAccount(studentAccount);
            when(userProfileRepository.findById(10L)).thenReturn(Optional.of(baseProfile));

            service.deleteProfile(10L);

            assertNull(studentAccount.getUserProfile());
            verify(userProfileRepository).delete(baseProfile);
        }

        @Test
        @DisplayName("deleteProfile funciona cuando accessAccount es nulo")
        void testDeleteProfileWhenAccountNull() {
            baseProfile.setAccessAccount(null);
            when(userProfileRepository.findById(10L)).thenReturn(Optional.of(baseProfile));

            service.deleteProfile(10L);

            verify(userProfileRepository).delete(baseProfile);
        }
    }
}
