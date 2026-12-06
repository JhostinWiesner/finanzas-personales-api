package com.icesi.mocks;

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
import com.icesi.service.IAcademicProgramService;
import com.icesi.service.ICurrencyService;
import com.icesi.service.impl.AccessAccountServiceImpl;
import com.icesi.util.BusinessClock;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para AccessAccountServiceImpl")
class AccessAccountServiceImplTest {

    @Mock
    private IAccessAccountRepository accessAccountRepository;

    @Mock
    private IRoleRepository roleRepository;

    @Mock
    private IUserSettingsRepository userSettingsRepository;

    @Mock
    private IAcademicProgramService academicProgramService;

    @Mock
    private ICurrencyService currencyService;

    @Mock
    private PasswordEncoder passwordEncoder;

    /** 03:00Z = 22:00 del 14 de marzo de 2026 en Bogotá: UTC ya está en el día siguiente. */
    @Spy
    private BusinessClock clock = new BusinessClock(Clock.fixed(Instant.parse("2026-03-15T03:00:00Z"), ZoneOffset.UTC));

    @InjectMocks
    private AccessAccountServiceImpl service;

    private AccessAccount baseAccount;
    private Role usuarioRole;
    private Role adminRole;

    @BeforeEach
    void setUp() {
        usuarioRole = Role.builder().id(1L).name("USER").build();
        adminRole = Role.builder().id(2L).name("ADMIN").build();

        baseAccount = AccessAccount.builder()
                .id(100L)
                .email("juan.aponza@u.icesi.edu.co")
                .fullName("Juan Jose Aponza")
                .status('A')
                .registrationDate(clock.today())
                .roles(new HashSet<>())
                .build();
    }

    @Nested
    @DisplayName("Registro de Estudiantes y Colaboradores")
    class RegisterStudentOrStaffTests {

        @Test
        @DisplayName("Registro exitoso con valores completos y moneda por defecto COP")
        void testRegisterSuccessDefaultCurrency() {
            AccessAccount input = AccessAccount.builder()
                    .email("estudiante@u.icesi.edu.co")
                    .fullName("Estudiante Icesi")
                    .build();

            when(accessAccountRepository.existsByEmail("estudiante@u.icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("USER")).thenReturn(Optional.of(usuarioRole));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(invocation -> {
                AccessAccount a = invocation.getArgument(0);
                a.setId(10L);
                return a;
            });
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(passwordEncoder.encode("Password123")).thenReturn("hash-bcrypt");
            Currency cop = Currency.builder().code("COP").name("Peso colombiano").symbol("$").build();
            AcademicProgram sistemas = AcademicProgram.builder().id(1L).name("Ingeniería de Sistemas").build();
            when(currencyService.findByCodeOrDefault(null)).thenReturn(cop);
            when(academicProgramService.findById(1L)).thenReturn(sistemas);

            AccessAccount result = service.registerStudentOrStaff(input, "Password123", 1L, null);

            assertNotNull(result);
            assertEquals(10L, result.getId());
            assertEquals('A', result.getStatus());
            assertTrue(result.getRoles().contains(usuarioRole));
            assertNotNull(result.getUserSettings());
            assertEquals(cop, result.getUserSettings().getCurrency());
            assertEquals(sistemas, result.getUserSettings().getAcademicProgram());
            assertEquals("hash-bcrypt", result.getPasswordHash());
            verify(passwordEncoder).encode("Password123");
            verify(accessAccountRepository).save(input);
            verify(userSettingsRepository).save(any(UserSettings.class));
        }

        @Test
        @DisplayName("CA-02 / CA-07: sin fecha de registro, a las 22:00 de Bogotá (UTC ya en D+1) se registra D")
        void testRegisterWithoutDateUsesBusinessToday() {
            AccessAccount input = AccessAccount.builder()
                    .email("nueva@u.icesi.edu.co")
                    .fullName("Cuenta Nueva")
                    .build();
            when(accessAccountRepository.existsByEmail("nueva@u.icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("USER")).thenReturn(Optional.of(usuarioRole));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(passwordEncoder.encode("Password123")).thenReturn("hash-bcrypt");
            when(currencyService.findByCodeOrDefault(null)).thenReturn(Currency.builder().code("COP").build());

            AccessAccount result = service.registerStudentOrStaff(input, "Password123", null, null);

            assertEquals(LocalDate.of(2026, 3, 14), result.getRegistrationDate());
        }

        @Test
        @DisplayName("Registro exitoso con dominio @icesi.edu.co, fecha predefinida y roles nulos")
        void testRegisterSuccessCustomCurrencyAndPredefinedDate() {
            AccessAccount input = AccessAccount.builder()
                    .email("profesor@icesi.edu.co")
                    .fullName("Profesor Icesi")
                    .registrationDate(LocalDate.of(2025, 2, 1))
                    .roles(null)
                    .build();

            when(accessAccountRepository.existsByEmail("profesor@icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("USER")).thenReturn(Optional.of(usuarioRole));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(invocation -> {
                AccessAccount a = invocation.getArgument(0);
                a.setId(20L);
                return a;
            });
            when(passwordEncoder.encode("Password123")).thenReturn("hash-bcrypt");

            Currency usd = Currency.builder().code("USD").name("Dólar estadounidense").symbol("US$").build();
            when(currencyService.findByCodeOrDefault("usd")).thenReturn(usd);

            AccessAccount result = service.registerStudentOrStaff(input, "Password123", null, "usd");

            assertNotNull(result);
            assertEquals(usd, result.getUserSettings().getCurrency());
            assertEquals(LocalDate.of(2025, 2, 1), result.getRegistrationDate());
            assertEquals("hash-bcrypt", result.getPasswordHash());
            verify(passwordEncoder).encode("Password123");
        }

        @Test
        @DisplayName("Falla si la cuenta es nula")
        void testRegisterNullAccount() {
            ValidationException ex = assertThrows(ValidationException.class,
                    () -> service.registerStudentOrStaff(null, "Password123!", 1L, "COP"));
            assertEquals("La cuenta de acceso no puede ser nula.", ex.getMessage());
        }

        @Test
        @DisplayName("CA-01 / RN-01: registra un correo de cualquier dominio")
        void testRegisterAnyEmailDomain() {
            AccessAccount input = AccessAccount.builder()
                    .email("Usuario@Gmail.com")
                    .fullName("Juan Perez")
                    .build();
            when(roleRepository.findByName("USER")).thenReturn(Optional.of(usuarioRole));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));
            when(passwordEncoder.encode("Password123!")).thenReturn("hash-bcrypt");

            AccessAccount result = service.registerStudentOrStaff(input, "Password123!", null, "COP");

            assertEquals("usuario@gmail.com", result.getEmail());
        }

        @Test
        @DisplayName("CA-02: falla si el correo no tiene un formato válido, sin guardar nada")
        void testRegisterInvalidEmailFormat() {
            AccessAccount input = AccessAccount.builder()
                    .email("usuario@")
                    .fullName("Juan Perez")
                    .build();

            ValidationException ex = assertThrows(ValidationException.class,
                    () -> service.registerStudentOrStaff(input, "Password123!", null, "COP"));
            assertEquals("El correo no tiene un formato válido.", ex.getMessage());
            verify(accessAccountRepository, never()).save(any(AccessAccount.class));
        }

        @Test
        @DisplayName("Falla si el correo es nulo o vacío")
        void testRegisterEmptyEmail() {
            AccessAccount input1 = AccessAccount.builder().email(null).fullName("Juan").build();
            AccessAccount input2 = AccessAccount.builder().email("   ").fullName("Juan").build();

            assertThrows(ValidationException.class, () -> service.registerStudentOrStaff(input1, "Password123!", null, "COP"));
            assertThrows(ValidationException.class, () -> service.registerStudentOrStaff(input2, "Password123!", null, "COP"));
        }

        @Test
        @DisplayName("RN-18 / CA-08: falla con ConflictException si el correo ya existe, sin guardar nada")
        void testRegisterEmailAlreadyExists() {
            AccessAccount input = AccessAccount.builder()
                    .email("Existente@U.icesi.edu.co ")
                    .fullName("Existente")
                    .build();
            when(accessAccountRepository.existsByEmail("existente@u.icesi.edu.co")).thenReturn(true);

            ConflictException ex = assertThrows(ConflictException.class,
                    () -> service.registerStudentOrStaff(input, "Password123!", 1L, "COP"));
            assertTrue(ex.getMessage().contains("ya se encuentra registrado"));
            verify(accessAccountRepository, never()).save(any(AccessAccount.class));
            verify(userSettingsRepository, never()).save(any(UserSettings.class));
        }

        @Test
        @DisplayName("Falla si el nombre completo es nulo o vacío")
        void testRegisterEmptyFullName() {
            AccessAccount input1 = AccessAccount.builder().email("test@u.icesi.edu.co").fullName(null).build();
            AccessAccount input2 = AccessAccount.builder().email("test@u.icesi.edu.co").fullName("   ").build();

            assertThrows(ValidationException.class, () -> service.registerStudentOrStaff(input1, "Password123!", null, "COP"));
            assertThrows(ValidationException.class, () -> service.registerStudentOrStaff(input2, "Password123!", null, "COP"));
        }

        @Test
        @DisplayName("Falla si el rol 'Usuario' no existe en el sistema")
        void testRegisterRoleNotFound() {
            AccessAccount input = AccessAccount.builder()
                    .email("test@u.icesi.edu.co")
                    .fullName("Juan Jose")
                    .build();
            when(accessAccountRepository.existsByEmail("test@u.icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("USER")).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class,
                    () -> service.registerStudentOrStaff(input, "Password123!", 1L, "COP"));
        }

        @Test
        @DisplayName("Falla con EntityNotFoundException si la moneda no existe")
        void testRegisterCurrencyNotFound() {
            AccessAccount input = AccessAccount.builder()
                    .email("test@u.icesi.edu.co")
                    .fullName("Juan Jose")
                    .build();
            when(accessAccountRepository.existsByEmail("test@u.icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("USER")).thenReturn(Optional.of(usuarioRole));
            when(currencyService.findByCodeOrDefault("XYZ")).thenThrow(new EntityNotFoundException("Moneda con código XYZ no encontrada."));

            EntityNotFoundException ex = assertThrows(EntityNotFoundException.class,
                    () -> service.registerStudentOrStaff(input, "Password123!", 1L, "XYZ"));
            assertTrue(ex.getMessage().contains("XYZ"));
            verify(accessAccountRepository, never()).save(any());
        }

        @Test
        @DisplayName("Falla con EntityNotFoundException si el programa académico no existe")
        void testRegisterProgramNotFound() {
            AccessAccount input = AccessAccount.builder()
                    .email("test@u.icesi.edu.co")
                    .fullName("Juan Jose")
                    .build();
            when(accessAccountRepository.existsByEmail("test@u.icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("USER")).thenReturn(Optional.of(usuarioRole));
            when(currencyService.findByCodeOrDefault("COP")).thenReturn(Currency.builder().code("COP").build());
            when(academicProgramService.findById(99L)).thenThrow(new EntityNotFoundException("Programa académico con ID 99 no encontrado."));

            assertThrows(EntityNotFoundException.class,
                    () -> service.registerStudentOrStaff(input, "Password123!", 99L, "COP"));
            verify(accessAccountRepository, never()).save(any());
        }

        @Test
        @DisplayName("Registro exitoso con moneda vacía y programa académico nulo usa COP por defecto")
        void testRegisterSuccessEmptyCurrencyAndNullProgram() {
            AccessAccount input = AccessAccount.builder()
                    .email("nuevo@u.icesi.edu.co")
                    .fullName("Nuevo Estudiante")
                    .build();

            when(accessAccountRepository.existsByEmail("nuevo@u.icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("USER")).thenReturn(Optional.of(usuarioRole));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(invocation -> {
                AccessAccount a = invocation.getArgument(0);
                a.setId(30L);
                return a;
            });
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(invocation -> invocation.getArgument(0));
            Currency cop = Currency.builder().code("COP").name("Peso colombiano").symbol("$").build();
            when(currencyService.findByCodeOrDefault("   ")).thenReturn(cop);

            AccessAccount result = service.registerStudentOrStaff(input, "Password123!", null, "   ");

            assertNotNull(result);
            assertEquals(cop, result.getUserSettings().getCurrency());
            assertNull(result.getUserSettings().getAcademicProgram());
            verifyNoInteractions(academicProgramService);
        }
    }

    @Nested
    @DisplayName("Creación de Cuentas Administrador")
    class CreateAdminAccountTests {

        @Test
        @DisplayName("Creación exitosa de cuenta administrador sin UserSettings")
        void testCreateAdminSuccess() {
            AccessAccount input = AccessAccount.builder()
                    .email("admin@icesi.edu.co")
                    .fullName("Admin General")
                    .build();

            when(accessAccountRepository.existsByEmail("admin@icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("ADMIN")).thenReturn(Optional.of(adminRole));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(passwordEncoder.encode("Password123")).thenReturn("hash-bcrypt");

            AccessAccount result = service.createAdminAccount(input, "Password123");

            assertNotNull(result);
            assertTrue(result.getRoles().contains(adminRole));
            assertNull(result.getUserSettings());
            assertEquals('A', result.getStatus());
            assertEquals("hash-bcrypt", result.getPasswordHash());
            verify(passwordEncoder).encode("Password123");
            verify(accessAccountRepository).save(input);
            verifyNoInteractions(userSettingsRepository);
        }

        @Test
        @DisplayName("CA-02 / CA-07: admin sin fecha de registro, a las 22:00 de Bogotá (UTC ya en D+1) se registra D")
        void testCreateAdminWithoutDateUsesBusinessToday() {
            AccessAccount input = AccessAccount.builder()
                    .email("admin3@icesi.edu.co")
                    .fullName("Admin Terciario")
                    .build();
            when(accessAccountRepository.existsByEmail("admin3@icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("ADMIN")).thenReturn(Optional.of(adminRole));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));
            when(passwordEncoder.encode("Password123")).thenReturn("hash-bcrypt");

            AccessAccount result = service.createAdminAccount(input, "Password123");

            assertEquals(LocalDate.of(2026, 3, 14), result.getRegistrationDate());
        }

        @Test
        @DisplayName("Creación exitosa de admin con fecha preestablecida y roles nulos")
        void testCreateAdminSuccessWithPreexistingDateAndNullRoles() {
            AccessAccount input = AccessAccount.builder()
                    .email("admin2@icesi.edu.co")
                    .fullName("Admin Secundario")
                    .registrationDate(LocalDate.of(2025, 1, 15))
                    .roles(null)
                    .build();

            when(accessAccountRepository.existsByEmail("admin2@icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("ADMIN")).thenReturn(Optional.of(adminRole));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));
            when(passwordEncoder.encode("Password123")).thenReturn("hash-bcrypt");

            AccessAccount result = service.createAdminAccount(input, "Password123");

            assertNotNull(result);
            assertEquals(LocalDate.of(2025, 1, 15), result.getRegistrationDate());
            assertTrue(result.getRoles().contains(adminRole));
            assertEquals("hash-bcrypt", result.getPasswordHash());
            verify(passwordEncoder).encode("Password123");
        }

        @Test
        @DisplayName("Falla si la cuenta admin es nula")
        void testCreateAdminNullAccount() {
            assertThrows(ValidationException.class, () -> service.createAdminAccount(null, "Admin123!"));
        }

        @Test
        @DisplayName("Falla si el correo del admin ya existe")
        void testCreateAdminEmailAlreadyExists() {
            AccessAccount input = AccessAccount.builder()
                    .email("admin@icesi.edu.co")
                    .fullName("Admin")
                    .build();
            when(accessAccountRepository.existsByEmail("admin@icesi.edu.co")).thenReturn(true);

            assertThrows(ValidationException.class, () -> service.createAdminAccount(input, "Admin123!"));
        }

        @Test
        @DisplayName("Falla si el nombre del admin es nulo o vacío")
        void testCreateAdminEmptyFullName() {
            AccessAccount input1 = AccessAccount.builder().email("admin@icesi.edu.co").fullName(null).build();
            AccessAccount input2 = AccessAccount.builder().email("admin@icesi.edu.co").fullName("   ").build();
            when(accessAccountRepository.existsByEmail("admin@icesi.edu.co")).thenReturn(false);

            assertThrows(ValidationException.class, () -> service.createAdminAccount(input1, "Admin123!"));
            assertThrows(ValidationException.class, () -> service.createAdminAccount(input2, "Admin123!"));
        }

        @Test
        @DisplayName("Falla si el rol Administrador no existe")
        void testCreateAdminRoleNotFound() {
            AccessAccount input = AccessAccount.builder()
                    .email("admin@icesi.edu.co")
                    .fullName("Admin")
                    .build();
            when(accessAccountRepository.existsByEmail("admin@icesi.edu.co")).thenReturn(false);
            when(roleRepository.findByName("ADMIN")).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class, () -> service.createAdminAccount(input, "Admin123!"));
        }
    }

    @Nested
    @DisplayName("Consultas de Cuentas")
    class QueryTests {

        @Test
        @DisplayName("findById retorna cuenta si existe")
        void testFindByIdSuccess() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));

            AccessAccount found = service.findById(100L);
            assertEquals(100L, found.getId());
            assertEquals("juan.aponza@u.icesi.edu.co", found.getEmail());
        }

        @Test
        @DisplayName("findById lanza EntityNotFoundException si no existe")
        void testFindByIdNotFound() {
            when(accessAccountRepository.findById(999L)).thenReturn(Optional.empty());

            EntityNotFoundException ex = assertThrows(EntityNotFoundException.class, () -> service.findById(999L));
            assertTrue(ex.getMessage().contains("999"));
        }

        @Test
        @DisplayName("findById lanza ValidationException si id es nulo")
        void testFindByIdNull() {
            assertThrows(ValidationException.class, () -> service.findById(null));
        }

        @Test
        @DisplayName("findByEmail retorna cuenta con correo normalizado")
        void testFindByEmailSuccess() {
            when(accessAccountRepository.findByEmail("juan.aponza@u.icesi.edu.co")).thenReturn(Optional.of(baseAccount));

            AccessAccount found = service.findByEmail("  JUAN.APONZA@U.ICESI.EDU.CO  ");
            assertEquals("juan.aponza@u.icesi.edu.co", found.getEmail());
        }

        @Test
        @DisplayName("findByEmail lanza EntityNotFoundException si no existe")
        void testFindByEmailNotFound() {
            when(accessAccountRepository.findByEmail("noexiste@u.icesi.edu.co")).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class, () -> service.findByEmail("noexiste@u.icesi.edu.co"));
        }

        @Test
        @DisplayName("findByEmail lanza ValidationException si email es nulo o vacío")
        void testFindByEmailNullOrEmpty() {
            assertThrows(ValidationException.class, () -> service.findByEmail(null));
            assertThrows(ValidationException.class, () -> service.findByEmail("   "));
        }

        @Test
        @DisplayName("findAll retorna página correctamente con pageable y sin pageable")
        void testFindAll() {
            Page<AccessAccount> page = new PageImpl<>(List.of(baseAccount));
            when(accessAccountRepository.findAll(any(Pageable.class))).thenReturn(page);

            Page<AccessAccount> result1 = service.findAll(PageRequest.of(0, 5));
            assertEquals(1, result1.getTotalElements());

            Page<AccessAccount> result2 = service.findAll(null);
            assertEquals(1, result2.getTotalElements());
        }

        @Test
        @DisplayName("findByStatus retorna lista con 'A' o 'I'")
        void testFindByStatusSuccess() {
            when(accessAccountRepository.findByStatus('A')).thenReturn(List.of(baseAccount));

            List<AccessAccount> active = service.findByStatus('A');
            assertEquals(1, active.size());
        }

        @Test
        @DisplayName("findByStatus retorna lista con estado inactivo 'I'")
        void testFindByStatusInactive() {
            when(accessAccountRepository.findByStatus('I')).thenReturn(List.of(baseAccount));

            List<AccessAccount> inactive = service.findByStatus('I');
            assertEquals(1, inactive.size());
        }

        @Test
        @DisplayName("findByStatus lanza ValidationException con estado inválido")
        void testFindByStatusInvalid() {
            assertThrows(ValidationException.class, () -> service.findByStatus(null));
            assertThrows(ValidationException.class, () -> service.findByStatus('X'));
        }

        @Test
        @DisplayName("findByRoleName retorna cuentas por rol")
        void testFindByRoleNameSuccess() {
            when(accessAccountRepository.findByRoles_Name("USER")).thenReturn(List.of(baseAccount));

            List<AccessAccount> list = service.findByRoleName("USER");
            assertEquals(1, list.size());
        }

        @Test
        @DisplayName("findByRoleName lanza ValidationException si nombre es nulo o vacío")
        void testFindByRoleNameInvalid() {
            assertThrows(ValidationException.class, () -> service.findByRoleName(null));
            assertThrows(ValidationException.class, () -> service.findByRoleName("   "));
        }
    }

    @Nested
    @DisplayName("Actualización y Gestión de Cuentas")
    class UpdateAndManagementTests {

        @Test
        @DisplayName("updateAccount actualiza nombre, foto y correo válido")
        void testUpdateAccountSuccess() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.existsByEmail("nuevo.correo@u.icesi.edu.co")).thenReturn(false);
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount details = AccessAccount.builder()
                    .fullName("Juan Jose Aponza Actualizado")
                    .email("nuevo.correo@u.icesi.edu.co")
                    .photo("http://cdn.icesi.edu.co/foto.png")
                    .build();

            AccessAccount updated = service.updateAccount(100L, details);

            assertEquals("Juan Jose Aponza Actualizado", updated.getFullName());
            assertEquals("nuevo.correo@u.icesi.edu.co", updated.getEmail());
            assertEquals("http://cdn.icesi.edu.co/foto.png", updated.getPhoto());
        }

        @Test
        @DisplayName("updateAccount ignora correo vacío, nombre vacío y foto nula")
        void testUpdateAccountEmptyFieldsIgnored() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount details = AccessAccount.builder()
                    .email("   ")
                    .fullName("   ")
                    .photo(null)
                    .build();

            AccessAccount updated = service.updateAccount(100L, details);

            assertEquals("Juan Jose Aponza", updated.getFullName());
            assertEquals("juan.aponza@u.icesi.edu.co", updated.getEmail());
        }

        @Test
        @DisplayName("updateAccount con mismo correo omite validación de duplicado")
        void testUpdateAccountSameEmail() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount details = AccessAccount.builder()
                    .email("juan.aponza@u.icesi.edu.co")
                    .fullName("Juan Actualizado")
                    .build();

            AccessAccount updated = service.updateAccount(100L, details);

            assertEquals("juan.aponza@u.icesi.edu.co", updated.getEmail());
            assertEquals("Juan Actualizado", updated.getFullName());
            verify(accessAccountRepository, never()).existsByEmail(any());
        }

        @Test
        @DisplayName("updateAccount ignora correo y nombre nulos")
        void testUpdateAccountNullEmailAndFullName() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount details = AccessAccount.builder()
                    .email(null)
                    .fullName(null)
                    .photo(null)
                    .build();

            AccessAccount updated = service.updateAccount(100L, details);

            assertEquals("Juan Jose Aponza", updated.getFullName());
            assertEquals("juan.aponza@u.icesi.edu.co", updated.getEmail());
        }

        @Test
        @DisplayName("updateAccount lanza ValidationException si los datos son nulos")
        void testUpdateAccountNullDetails() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            assertThrows(ValidationException.class, () -> service.updateAccount(100L, null));
        }

        @Test
        @DisplayName("updateAccount lanza ValidationException si el nuevo correo ya existe")
        void testUpdateAccountEmailInUse() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.existsByEmail("otro@u.icesi.edu.co")).thenReturn(true);

            AccessAccount details = AccessAccount.builder().email("otro@u.icesi.edu.co").build();

            ValidationException ex = assertThrows(ValidationException.class, () -> service.updateAccount(100L, details));
            assertTrue(ex.getMessage().contains("ya se encuentra en uso"));
        }

        @Test
        @DisplayName("CA-22 / RN-09: updateProfile guarda nombre y foto recortados y no toca el correo")
        void testUpdateProfileSuccess() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount updated = service.updateProfile(100L, "  Juan Nuevo  ", " https://cdn.icesi.edu.co/foto.png ");

            assertEquals("Juan Nuevo", updated.getFullName());
            assertEquals("https://cdn.icesi.edu.co/foto.png", updated.getPhoto());
            assertEquals("juan.aponza@u.icesi.edu.co", updated.getEmail());
            verify(accessAccountRepository, never()).existsByEmail(any());
        }

        @Test
        @DisplayName("CA-46 / RN-12: updateProfile con foto nula quita la foto")
        void testUpdateProfileNullPhotoClearsPhoto() {
            baseAccount.setPhoto("https://cdn.icesi.edu.co/vieja.png");
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount updated = service.updateProfile(100L, "Juan", null);

            assertNull(updated.getPhoto());
        }

        @Test
        @DisplayName("CA-46 / RN-12: updateProfile con foto en blanco quita la foto")
        void testUpdateProfileBlankPhotoClearsPhoto() {
            baseAccount.setPhoto("https://cdn.icesi.edu.co/vieja.png");
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount updated = service.updateProfile(100L, "Juan", "   ");

            assertNull(updated.getPhoto());
        }

        @Test
        @DisplayName("CA-24: updateProfile rechaza un nombre nulo o en blanco sin guardar")
        void testUpdateProfileBlankFullName() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));

            assertThrows(ValidationException.class, () -> service.updateProfile(100L, null, "https://x.co/f.png"));
            assertThrows(ValidationException.class, () -> service.updateProfile(100L, "   ", "https://x.co/f.png"));
            verify(accessAccountRepository, never()).save(any(AccessAccount.class));
            assertEquals("Juan Jose Aponza", baseAccount.getFullName());
        }

        @Test
        @DisplayName("RN-01: updateProfile con una cuenta inexistente lanza EntityNotFoundException")
        void testUpdateProfileUnknownAccount() {
            when(accessAccountRepository.findById(999L)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class, () -> service.updateProfile(999L, "Juan", null));
            verify(accessAccountRepository, never()).save(any(AccessAccount.class));
        }

        @Test
        @DisplayName("changePassword actualiza correctamente la contraseña")
        void testChangePasswordSuccess() {
            baseAccount.setPasswordHash("hash-old");
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(passwordEncoder.matches("OldPassword123!", "hash-old")).thenReturn(true);
            when(passwordEncoder.matches("NewSecurePassword456!", "hash-old")).thenReturn(false);
            when(passwordEncoder.encode("NewSecurePassword456!")).thenReturn("hash-new");

            service.changePassword(100L, "OldPassword123!", "NewSecurePassword456!");

            assertEquals("hash-new", baseAccount.getPasswordHash());
            verify(accessAccountRepository).save(baseAccount);
        }

        @Test
        @DisplayName("changePassword falla con contraseña actual incorrecta o vacía")
        void testChangePasswordWrongOld() {
            baseAccount.setPasswordHash("hash-old");
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(passwordEncoder.matches("WrongOld1!", "hash-old")).thenReturn(false);

            assertThrows(ValidationException.class, () -> service.changePassword(100L, null, "NewPass1!"));
            assertThrows(ValidationException.class, () -> service.changePassword(100L, "WrongOld1!", "NewPass1!"));
            verify(passwordEncoder, never()).encode(any());
        }

        @Test
        @DisplayName("changePassword falla si la contraseña actual es vacía o en blanco")
        void testChangePasswordEmptyOld() {
            baseAccount.setPasswordHash("hash-old");
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));

            assertThrows(ValidationException.class, () -> service.changePassword(100L, "", "NewPass1!"));
            assertThrows(ValidationException.class, () -> service.changePassword(100L, "   ", "NewPass1!"));
        }

        @Test
        @DisplayName("changePassword falla si la nueva contraseña es igual a la actual")
        void testChangePasswordSamePassword() {
            baseAccount.setPasswordHash("hash-old");
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(passwordEncoder.matches("Password123!", "hash-old")).thenReturn(true);

            ValidationException ex = assertThrows(ValidationException.class,
                    () -> service.changePassword(100L, "Password123!", "Password123!"));
            assertTrue(ex.getMessage().contains("debe ser diferente"));
        }

        @Test
        @DisplayName("activateAccount y deactivateAccount cambian el estado")
        void testActivateAndDeactivate() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));

            service.deactivateAccount(100L);
            assertEquals('I', baseAccount.getStatus());

            service.activateAccount(100L);
            assertEquals('A', baseAccount.getStatus());

            verify(accessAccountRepository, times(2)).save(baseAccount);
        }

        @Test
        @DisplayName("deleteAccount elimina la cuenta")
        void testDeleteAccount() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));

            service.deleteAccount(100L);
            verify(accessAccountRepository).delete(baseAccount);
        }
    }

    @Nested
    @DisplayName("Gestión de Roles y Regla de Negocio: Evite usuarios sin Rol")
    class RoleManagementTests {

        @Test
        @DisplayName("assignRole agrega rol si existe")
        void testAssignRoleSuccess() {
            baseAccount.getRoles().add(usuarioRole);
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(roleRepository.findByName("ADMIN")).thenReturn(Optional.of(adminRole));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount result = service.assignRole(100L, "ADMIN");

            assertEquals(2, result.getRoles().size());
            assertTrue(result.getRoles().contains(adminRole));
        }

        @Test
        @DisplayName("assignRole inicializa conjunto de roles si es nulo")
        void testAssignRoleWhenRolesNull() {
            baseAccount.setRoles(null);
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(roleRepository.findByName("USER")).thenReturn(Optional.of(usuarioRole));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount result = service.assignRole(100L, "USER");

            assertNotNull(result.getRoles());
            assertEquals(1, result.getRoles().size());
        }

        @Test
        @DisplayName("assignRole falla si rol no existe o nombre vacío")
        void testAssignRoleFailures() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(roleRepository.findByName("Inexistente")).thenReturn(Optional.empty());

            assertThrows(ValidationException.class, () -> service.assignRole(100L, null));
            assertThrows(ValidationException.class, () -> service.assignRole(100L, "  "));
            assertThrows(EntityNotFoundException.class, () -> service.assignRole(100L, "Inexistente"));
        }

        @Test
        @DisplayName("removeRole elimina rol secundario exitosamente")
        void testRemoveRoleSuccess() {
            baseAccount.getRoles().add(usuarioRole);
            baseAccount.getRoles().add(adminRole);
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount result = service.removeRole(100L, "ADMIN");

            assertEquals(1, result.getRoles().size());
            assertTrue(result.getRoles().contains(usuarioRole));
            assertFalse(result.getRoles().contains(adminRole));
        }

        @Test
        @DisplayName("removeRole para rol Usuario elimina UserSettings asociado")
        void testRemoveUsuarioRoleCascadesSettingsRemoval() {
            baseAccount.getRoles().add(usuarioRole);
            baseAccount.getRoles().add(adminRole);
            UserSettings settings = UserSettings.builder()
                    .accessAccountId(100L)
                    .accessAccount(baseAccount)
                    .currency(Currency.builder().code("COP").build())
                    .build();
            baseAccount.setUserSettings(settings);

            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount result = service.removeRole(100L, "USER");

            assertNull(result.getUserSettings());
            verify(userSettingsRepository).delete(settings);
            assertTrue(result.getRoles().contains(adminRole));
        }

        @Test
        @DisplayName("removeRole para rol Usuario cuando settings es nulo no causa error")
        void testRemoveUsuarioRoleWhenSettingsNull() {
            baseAccount.getRoles().add(usuarioRole);
            baseAccount.getRoles().add(adminRole);
            baseAccount.setUserSettings(null);

            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount result = service.removeRole(100L, "USER");

            assertNull(result.getUserSettings());
            verifyNoInteractions(userSettingsRepository);
            assertTrue(result.getRoles().contains(adminRole));
        }

        @Test
        @DisplayName("Regla de negocio: Evite usuarios sin Rol impide eliminar el último rol")
        void testEnforceAtLeastOneRoleOnRemove() {
            baseAccount.getRoles().add(usuarioRole);
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));

            ValidationException ex = assertThrows(ValidationException.class,
                    () -> service.removeRole(100L, "USER"));

            assertEquals("Evite usuarios sin Rol: un usuario debe tener al menos un rol asignado.", ex.getMessage());
            verify(accessAccountRepository, never()).save(any());
        }

        @Test
        @DisplayName("removeRole falla si roles es nulo o rol no asignado")
        void testRemoveRoleFailures() {
            baseAccount.setRoles(null);
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));

            assertThrows(ValidationException.class, () -> service.removeRole(100L, null));
            assertThrows(ValidationException.class, () -> service.removeRole(100L, ""));
            assertThrows(ValidationException.class, () -> service.removeRole(100L, "USER"));

            baseAccount.setRoles(new HashSet<>(List.of(usuarioRole, adminRole)));
            assertThrows(ValidationException.class, () -> service.removeRole(100L, "Profesor"));
        }

        @Test
        @DisplayName("enforceAtLeastOneRole rechaza roles nulos")
        void shouldRejectNullRoles() throws Exception {
            // Arrange
            Method enforceMethod = AccessAccountServiceImpl.class
                .getDeclaredMethod("enforceAtLeastOneRole", AccessAccount.class);
            enforceMethod.setAccessible(true);

            AccessAccount accountWithoutRoles = AccessAccount.builder()
                .roles(null)
                .build();

            // Act
            InvocationTargetException exception = assertThrows(
                InvocationTargetException.class,
                () -> enforceMethod.invoke(service, accountWithoutRoles));

            // Assert
            assertInstanceOf(ValidationException.class, exception.getCause());
        }

        @Test
        @DisplayName("enforceAtLeastOneRole rechaza roles vacíos")
        void shouldRejectEmptyRoles() throws Exception {
            // Arrange
            Method enforceMethod = AccessAccountServiceImpl.class
                .getDeclaredMethod("enforceAtLeastOneRole", AccessAccount.class);
            enforceMethod.setAccessible(true);

            AccessAccount accountWithEmptyRoles = AccessAccount.builder()
                .roles(new HashSet<>())
                .build();

            // Act
            InvocationTargetException exception = assertThrows(
                InvocationTargetException.class,
                () -> enforceMethod.invoke(service, accountWithEmptyRoles));

            // Assert
            assertInstanceOf(ValidationException.class, exception.getCause());
        }

        @Test
        @DisplayName("removeRole ignora roles con nombre nulo al buscar coincidencia")
        void testRemoveRoleIgnoresNullNamedRoles() {
            Role nullNamedRole = Role.builder().id(99L).name(null).build();
            baseAccount.setRoles(new LinkedHashSet<>(List.of(usuarioRole, nullNamedRole, adminRole)));
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(accessAccountRepository.save(any(AccessAccount.class))).thenAnswer(i -> i.getArgument(0));

            AccessAccount result = service.removeRole(100L, "ADMIN");

            assertEquals(2, result.getRoles().size());
            assertTrue(result.getRoles().contains(nullNamedRole));
            assertTrue(result.getRoles().contains(usuarioRole));
        }

        @Test
        @DisplayName("validateEmail lanza ValidationException si no contiene arroba")
        void testValidateEmailNoAtSymbol() {
            AccessAccount input = AccessAccount.builder()
                .email("usuarioSinArroba")
                .fullName("Usuario")
                .build();

            assertThrows(ValidationException.class,
                () -> service.registerStudentOrStaff(input, "Password123!", 1L, "COP"));
        }
    }

    @Nested
    @DisplayName("Búsqueda y filtros de cuentas")
    class SearchTests {

        @SuppressWarnings("unchecked")
        private final Root<AccessAccount> root = mock(Root.class, RETURNS_DEEP_STUBS);
        private final CriteriaQuery<?> criteriaQuery = mock(CriteriaQuery.class);
        private final CriteriaBuilder builder = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);

        @SuppressWarnings("unchecked")
        private Specification<AccessAccount> capturedSpec(String text, String role, String status) {
            when(accessAccountRepository.findAll(any(Specification.class), any(Pageable.class)))
                    .thenReturn(Page.empty());
            service.search(text, role, status, PageRequest.of(0, 10));
            ArgumentCaptor<Specification<AccessAccount>> captor = ArgumentCaptor.forClass(Specification.class);
            verify(accessAccountRepository).findAll(captor.capture(), any(Pageable.class));
            return captor.getValue();
        }

        @SuppressWarnings("unchecked")
        private Pageable capturedPageable(Pageable pageable) {
            when(accessAccountRepository.findAll(any(Specification.class), any(Pageable.class)))
                    .thenReturn(Page.empty());
            service.search(null, null, null, pageable);
            ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
            verify(accessAccountRepository).findAll(any(Specification.class), captor.capture());
            return captor.getValue();
        }

        private void apply(Specification<AccessAccount> spec) {
            spec.toPredicate(root, criteriaQuery, builder);
        }

        @Test
        @DisplayName("CA-11: sin criterios no agrega ningún predicado y no consulta roles")
        void noCriteria() {
            apply(capturedSpec(null, null, null));

            verify(builder, never()).like(any(Expression.class), anyString(), anyChar());
            verify(builder, never()).equal(any(Expression.class), any(Object.class));
            verifyNoInteractions(roleRepository);
        }

        @Test
        @DisplayName("CA-36: el orden es fijo por nombre y luego id; se ignora el Sort recibido")
        void fixedOrderIgnoresIncomingSort() {
            Pageable result = capturedPageable(PageRequest.of(2, 7, Sort.by(Sort.Direction.DESC, "email")));

            assertEquals(2, result.getPageNumber());
            assertEquals(7, result.getPageSize());
            assertEquals(Sort.by(Sort.Direction.ASC, "fullName").and(Sort.by(Sort.Direction.ASC, "id")),
                    result.getSort());
        }

        @Test
        @DisplayName("CA-34: un Pageable nulo usa la página 0 de 10")
        void nullPageableUsesDefaults() {
            Pageable result = capturedPageable(null);

            assertEquals(0, result.getPageNumber());
            assertEquals(10, result.getPageSize());
        }

        @Test
        @DisplayName("CA-34: un Pageable sin paginar usa la página 0 de 10")
        void unpagedUsesDefaults() {
            Pageable result = capturedPageable(Pageable.unpaged());

            assertEquals(0, result.getPageNumber());
            assertEquals(10, result.getPageSize());
        }

        @Test
        @DisplayName("CA-08: el texto busca en nombre y correo en minúsculas y sin espacios en los extremos")
        void textSearchesNameAndEmail() {
            apply(capturedSpec("  AnA  ", null, null));

            verify(builder, times(2)).like(any(Expression.class), eq("%ana%"), eq('\\'));
            verify(builder).or(any(Predicate.class), any(Predicate.class));
        }

        @Test
        @DisplayName("CA-35: % _ y \\ del texto se escapan como literales")
        void wildcardsAreEscaped() {
            apply(capturedSpec("50%_a\\b", null, null));

            verify(builder, times(2)).like(any(Expression.class), eq("%50\\%\\_a\\\\b%"), eq('\\'));
        }

        @Test
        @DisplayName("CA-35: un texto de más de 100 caracteres se recorta a 100")
        void longTextIsTruncated() {
            apply(capturedSpec("x".repeat(150), null, null));

            verify(builder, times(2)).like(any(Expression.class), eq("%" + "x".repeat(100) + "%"), eq('\\'));
        }

        @Test
        @DisplayName("CA-34: un texto en blanco se descarta")
        void blankTextIsDropped() {
            apply(capturedSpec("   ", null, null));

            verify(builder, never()).like(any(Expression.class), anyString(), anyChar());
        }

        @Test
        @DisplayName("CA-09: un rol existente se filtra con el nombre resuelto")
        void existingRoleIsApplied() {
            when(roleRepository.findByName("ADMIN")).thenReturn(Optional.of(adminRole));

            apply(capturedSpec(null, " ADMIN ", null));

            verify(roleRepository).findByName("ADMIN");
            verify(builder).equal(any(Expression.class), eq("ADMIN"));
        }

        @Test
        @DisplayName("CA-34: un rol inexistente se descarta sin error")
        void unknownRoleIsDropped() {
            when(roleRepository.findByName("NOEXISTE")).thenReturn(Optional.empty());

            apply(capturedSpec(null, "NOEXISTE", null));

            verify(builder, never()).equal(any(Expression.class), any(Object.class));
        }

        @Test
        @DisplayName("CA-09: el estado A o I (sin distinguir mayúsculas) se filtra")
        void validStatusIsApplied() {
            apply(capturedSpec(null, null, "i"));

            verify(builder).equal(any(Expression.class), eq('I'));
        }

        @Test
        @DisplayName("CA-34: un estado inválido se descarta sin error")
        void invalidStatusIsDropped() {
            apply(capturedSpec(null, null, "X"));

            verify(builder, never()).equal(any(Expression.class), any(Object.class));
        }
    }

    @Nested
    @DisplayName("Restablecimiento de contraseña por un administrador (RF7)")
    class ResetPasswordTests {

        @Test
        @DisplayName("CA-22: guarda el hash de la nueva contraseña sin pedir ni comparar la anterior")
        void resetsPasswordWithoutOldOne() {
            baseAccount.setPasswordHash("hash-old");
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(passwordEncoder.encode("NuevaClave123")).thenReturn("hash-new");

            service.resetPassword(100L, "NuevaClave123");

            assertEquals("hash-new", baseAccount.getPasswordHash());
            verify(accessAccountRepository).save(baseAccount);
            verify(passwordEncoder, never()).matches(any(), any());
        }

        @Test
        @DisplayName("C-02: acepta una contraseña igual a la actual")
        void acceptsSamePassword() {
            baseAccount.setPasswordHash("hash-same");
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(passwordEncoder.encode("MismaClave123")).thenReturn("hash-same");

            service.resetPassword(100L, "MismaClave123");

            verify(accessAccountRepository).save(baseAccount);
            verify(passwordEncoder, never()).matches(any(), any());
        }

        @Test
        @DisplayName("C-02: acepta restablecer una cuenta inactiva y no cambia su estado")
        void acceptsInactiveAccount() {
            baseAccount.setStatus('I');
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));
            when(passwordEncoder.encode("NuevaClave123")).thenReturn("hash-new");

            service.resetPassword(100L, "NuevaClave123");

            assertEquals("hash-new", baseAccount.getPasswordHash());
            assertEquals('I', baseAccount.getStatus());
            verify(accessAccountRepository).save(baseAccount);
        }

        @Test
        @DisplayName("CA-23 / RN-05: una contraseña débil, nula o en blanco se rechaza y no se guarda")
        void rejectsWeakPasswords() {
            when(accessAccountRepository.findById(100L)).thenReturn(Optional.of(baseAccount));

            assertThrows(ValidationException.class, () -> service.resetPassword(100L, "corta1A"));
            assertThrows(ValidationException.class, () -> service.resetPassword(100L, "sinmayusculas123"));
            assertThrows(ValidationException.class, () -> service.resetPassword(100L, "SINMINUSCULAS123"));
            assertThrows(ValidationException.class, () -> service.resetPassword(100L, "SinNumeroAlguno"));
            assertThrows(ValidationException.class, () -> service.resetPassword(100L, null));
            assertThrows(ValidationException.class, () -> service.resetPassword(100L, "        "));

            verify(accessAccountRepository, never()).save(any(AccessAccount.class));
            verify(passwordEncoder, never()).encode(any());
        }

        @Test
        @DisplayName("CA-26: un id inexistente lanza EntityNotFoundException y no guarda")
        void unknownAccount() {
            when(accessAccountRepository.findById(999L)).thenReturn(Optional.empty());

            assertThrows(EntityNotFoundException.class, () -> service.resetPassword(999L, "NuevaClave123"));

            verify(accessAccountRepository, never()).save(any(AccessAccount.class));
        }

        @Test
        @DisplayName("CA-26: un id nulo lanza ValidationException")
        void nullId() {
            assertThrows(ValidationException.class, () -> service.resetPassword(null, "NuevaClave123"));

            verifyNoInteractions(passwordEncoder);
        }
    }
}
