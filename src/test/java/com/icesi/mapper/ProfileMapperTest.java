package com.icesi.mapper;

import com.icesi.dto.request.ChangePasswordRequest;
import com.icesi.dto.request.ProfileUpdateRequest;
import com.icesi.dto.request.RegisterRequest;
import com.icesi.dto.request.SettingsRequest;
import com.icesi.dto.response.ProfileResponse;
import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import com.icesi.model.UserSettings;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;

import java.lang.reflect.RecordComponent;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("user-profile: mapeo y validación de los DTOs del perfil")
class ProfileMapperTest {

    private final ProfileMapper mapper = Mappers.getMapper(ProfileMapper.class);
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private AccessAccount account(UserSettings settings, Role... roles) {
        AccessAccount account = AccessAccount.builder()
                .id(7L)
                .email("laura.perez@icesi.edu.co")
                .passwordHash("$2a$12$hash-secreto")
                .fullName("Laura Pérez")
                .photo("https://example.com/laura.png")
                .status('A')
                .registrationDate(LocalDate.of(2026, 2, 1))
                .roles(new LinkedHashSet<>(Arrays.asList(roles)))
                .userSettings(settings)
                .build();
        return account;
    }

    private UserSettings settings() {
        return UserSettings.builder()
                .currencyCode("USD")
                .build();
    }

    private Set<String> fieldsWithErrors(Object dto) {
        Set<String> fields = new java.util.TreeSet<>();
        for (ConstraintViolation<Object> v : validator.validate(dto)) {
            fields.add(v.getPropertyPath().toString());
        }
        return fields;
    }

    @Test
    @DisplayName("CA-17: aplana la moneda y devuelve los roles como lista ordenada de nombres")
    void entityWithSettings() {
        ProfileResponse dto = mapper.entityToDto(account(settings(),
                Role.builder().id(2L).name("USER").build(), Role.builder().id(1L).name("ADMIN").build()));

        assertEquals(7L, dto.id());
        assertEquals("laura.perez@icesi.edu.co", dto.email());
        assertEquals("Laura Pérez", dto.fullName());
        assertEquals("https://example.com/laura.png", dto.photo());
        assertEquals(LocalDate.of(2026, 2, 1), dto.registrationDate());
        assertEquals(java.util.List.of("ADMIN", "USER"), dto.roles());
        assertEquals("USD", dto.currencyCode());
        assertEquals("Dólar estadounidense", dto.currencyName());
        assertEquals("US$", dto.currencySymbol());
    }

    @Test
    @DisplayName("CA-45: una cuenta sin preferencias devuelve la moneda nula")
    void entityWithoutSettings() {
        ProfileResponse dto = mapper.entityToDto(account(null, Role.builder().id(1L).name("ADMIN").build()));

        assertEquals(java.util.List.of("ADMIN"), dto.roles());
        assertNull(dto.currencyCode());
        assertNull(dto.currencyName());
        assertNull(dto.currencySymbol());
    }

    @Test
    @DisplayName("CA-20 / RN-13: la respuesta no tiene ningún campo de contraseña ni de hash")
    void responseHasNoSecrets() {
        for (RecordComponent component : ProfileResponse.class.getRecordComponents()) {
            String name = component.getName().toLowerCase();
            assertFalse(name.contains("password") || name.contains("hash"), component.getName());
        }
        ProfileResponse dto = mapper.entityToDto(account(settings(), Role.builder().name("USER").build()));
        assertFalse(dto.toString().contains("hash-secreto"));
    }

    @Test
    @DisplayName("RN-04: dtoToEntity solo asigna correo y nombre; contraseña, estado, roles y fecha los resuelve el servicio")
    void dtoToEntityOnlyEmailAndName() {
        AccessAccount entity = mapper.dtoToEntity(new RegisterRequest(
                "ana@u.icesi.edu.co", "Ana", "Clave12345", "Clave12345", "USD"));

        assertEquals("ana@u.icesi.edu.co", entity.getEmail());
        assertEquals("Ana", entity.getFullName());
        assertNull(entity.getId());
        assertNull(entity.getPasswordHash());
        assertNull(entity.getPhoto());
        assertNull(entity.getStatus());
        assertNull(entity.getRegistrationDate());
        assertNull(entity.getUserSettings());
        assertTrue(entity.getRoles().isEmpty());
    }

    // ---------- Validación de los requests ----------

    @Test
    @DisplayName("CA-12: RegisterRequest rechaza correo, nombre, contraseña y confirmación en blanco o ausentes")
    void registerRequestBlankFields() {
        assertEquals(Set.of("email", "fullName", "password", "confirmPassword", "currencyCode"),
                fieldsWithErrors(new RegisterRequest(null, "  ", "", null, null)));
    }

    @Test
    @DisplayName("CA-25 / RN-12: RegisterRequest respeta los largos máximos de las columnas y de BCrypt")
    void registerRequestMaxLengths() {
        String long151 = "a".repeat(151);
        assertEquals(Set.of("email", "fullName", "password", "currencyCode"),
                fieldsWithErrors(new RegisterRequest(long151, long151, "A".repeat(73), "x", "COPX")));
        assertTrue(fieldsWithErrors(new RegisterRequest("a@u.icesi.edu.co", "Ana", "A".repeat(72), "x", "COP")).isEmpty());
    }

    @Test
    @DisplayName("RN-06: passwordsMatch compara contraseña y confirmación")
    void passwordsMatch() {
        assertTrue(new RegisterRequest("a@u.icesi.edu.co", "Ana", "Clave12345", "Clave12345", null).passwordsMatch());
        assertFalse(new RegisterRequest("a@u.icesi.edu.co", "Ana", "Clave12345", "Otra12345", null).passwordsMatch());
        assertFalse(new RegisterRequest("a@u.icesi.edu.co", "Ana", null, null, null).passwordsMatch());
        assertTrue(new ChangePasswordRequest("Vieja12345", "Nueva12345", "Nueva12345").passwordsMatch());
        assertFalse(new ChangePasswordRequest("Vieja12345", "Nueva12345", "Distinta1").passwordsMatch());
        assertFalse(new ChangePasswordRequest("Vieja12345", null, null).passwordsMatch());
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.com/a.png", "http://example.com/a.png"})
    @DisplayName("CA-22: ProfileUpdateRequest acepta una foto URL http o https")
    void photoValidUrls(String photo) {
        assertTrue(fieldsWithErrors(new ProfileUpdateRequest("Ana", photo)).isEmpty());
    }

    @Test
    @DisplayName("CA-46: ProfileUpdateRequest acepta la foto nula o vacía (así se quita)")
    void photoNullOrEmptyIsValid() {
        assertTrue(fieldsWithErrors(new ProfileUpdateRequest("Ana", null)).isEmpty());
        assertTrue(fieldsWithErrors(new ProfileUpdateRequest("Ana", "")).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"   ", "ftp://example.com/a.png", "laura.png", "https://exa mple.com/a.png"})
    @DisplayName("CA-47: ProfileUpdateRequest rechaza una foto que no es URL http o https")
    void photoInvalid(String photo) {
        assertEquals(Set.of("photo"), fieldsWithErrors(new ProfileUpdateRequest("Ana", photo)));
    }

    @Test
    @DisplayName("CA-24 / CA-25: ProfileUpdateRequest rechaza nombre en blanco, nombre largo y foto larga")
    void profileUpdateNameAndLengths() {
        assertEquals(Set.of("fullName"), fieldsWithErrors(new ProfileUpdateRequest("  ", null)));
        assertEquals(Set.of("fullName"), fieldsWithErrors(new ProfileUpdateRequest("a".repeat(151), null)));
        assertEquals(Set.of("photo"),
                fieldsWithErrors(new ProfileUpdateRequest("Ana", "https://e.co/" + "a".repeat(1024))));
    }

    @Test
    @DisplayName("CA-25: SettingsRequest exige una moneda vigente")
    void settingsRequest() {
        assertTrue(fieldsWithErrors(new SettingsRequest("USD")).isEmpty());
        assertEquals(Set.of("currencyCode"), fieldsWithErrors(new SettingsRequest(null)));
        assertEquals(Set.of("currencyCode"), fieldsWithErrors(new SettingsRequest("   ")));
        assertEquals(Set.of("currencyCode"), fieldsWithErrors(new SettingsRequest("DEM")));
    }

    @Test
    @DisplayName("CA-36: ChangePasswordRequest rechaza campos en blanco o ausentes y contraseñas de más de 72 caracteres")
    void changePasswordRequest() {
        assertEquals(Set.of("currentPassword", "newPassword", "confirmPassword"),
                fieldsWithErrors(new ChangePasswordRequest(null, " ", "")));
        assertEquals(Set.of("newPassword"),
                fieldsWithErrors(new ChangePasswordRequest("Vieja12345", "A".repeat(73), "x")));
    }
}
