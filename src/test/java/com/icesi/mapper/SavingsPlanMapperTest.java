package com.icesi.mapper;

import static org.junit.jupiter.api.Assertions.*;

import com.icesi.dto.request.SavingsPlanRequest;
import com.icesi.model.AccessAccount;
import com.icesi.model.SavingsPlan;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;

@DisplayName("M6: contrato y mapeo de planes de ahorro")
class SavingsPlanMapperTest {
    private final SavingsPlanMapper mapper = Mappers.getMapper(SavingsPlanMapper.class);
    private SavingsPlanRequest request(String shared, String amount) {
        return new SavingsPlanRequest(
            "Viaje", "Vacaciones", new BigDecimal(amount), LocalDate.of(2026, 12, 31), shared);
    }
    @ParameterizedTest
    @ValueSource(strings = {"S", "N"})
    @DisplayName("CA-01: convierte campos editables sin permitir identidad, dueño ni estado")
    void input(String shared) {
        var entity = mapper.dtoToEntity(request(shared, "100000.00"));
        assertEquals("Viaje", entity.getName());
        assertEquals("Vacaciones", entity.getDescription());
        assertEquals(new BigDecimal("100000.00"), entity.getTargetAmount());
        assertEquals(LocalDate.of(2026, 12, 31), entity.getTargetDate());
        assertEquals(shared.charAt(0), entity.getShared());
        assertNull(entity.getId());
        assertNull(entity.getOwner());
        assertNull(entity.getStatus());
        assertNotNull(entity.getParticipants());
        assertTrue(entity.getParticipants().isEmpty());
    }
    @ParameterizedTest
    @ValueSource(chars = {'A', 'C', 'R'})
    @DisplayName("CA-03: aplana el dueño y convierte los códigos sin exponer la cuenta de acceso")
    void output(char status) {
        var entity = mapper.dtoToEntity(request("S", "100000.00"));
        entity.setId(10L);
        entity.setStatus(status);
        entity.setOwner(AccessAccount.builder().id(2L).fullName("Laura").build());
        var dto = mapper.entityToDto(entity);
        assertEquals(10L, dto.id());
        assertEquals("Laura", dto.ownerName());
        assertEquals("S", dto.shared());
        assertEquals(String.valueOf(status), dto.status());
        assertEquals("Viaje", dto.name());
        assertEquals("Vacaciones", dto.description());
        assertEquals(entity.getTargetAmount(), dto.targetAmount());
        assertEquals(entity.getTargetDate(), dto.targetDate());
    }
    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1.001", "1000000000000"})
    @DisplayName("CA-01: rechaza metas inválidas sin redondear")
    void invalidMoney(String amount) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertTrue(factory.getValidator()
                    .validate(request("S", amount))
                    .stream()
                    .anyMatch(v -> v.getPropertyPath().toString().equals("targetAmount")));
        }
    }
    @ParameterizedTest
    @ValueSource(strings = {"", "SN", "X", "s"})
    @DisplayName("CA-01: rechaza modalidades fuera de S y N")
    void invalidShared(String shared) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertFalse(factory.getValidator().validate(request(shared, "1")).isEmpty());
        }
    }
    @Test
    @DisplayName("CA-01: exige campos obligatorios y limita los textos")
    void required() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertEquals(4,
                validator.validate(new SavingsPlanRequest(null, null, null, null, null))
                    .stream()
                    .map(v -> v.getPropertyPath().toString())
                    .distinct()
                    .count());
            assertEquals(2,
                validator
                    .validate(new SavingsPlanRequest(
                        "x".repeat(101), "x".repeat(256), BigDecimal.ONE, LocalDate.now(), "N"))
                    .size());
            assertTrue(validator.validate(request("N", "999999999999.99")).isEmpty());
        }
    }
    @Test
    @DisplayName("El mapeo conserva los nulos sin inventar datos")
    void nullMapping() {
        assertNull(mapper.entityToDto(null));
        assertNull(mapper.dtoToEntity(null));
        assertNull(mapper.entityToDto(new SavingsPlan()).status());
        assertNull(mapper.entityToDto(new SavingsPlan()).shared());
        assertNull(mapper.entityToDto(new SavingsPlan()).ownerName());
        assertNull(mapper.dtoToEntity(new SavingsPlanRequest(null, null, null, null, null)).getShared());
        assertNull(mapper.dtoToEntity(new SavingsPlanRequest(null, null, null, null, "")).getShared());
    }
}
