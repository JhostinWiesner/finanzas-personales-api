package com.icesi.mapper;

import static org.junit.jupiter.api.Assertions.*;

import com.icesi.dto.request.ParticipantGoalRequest;
import com.icesi.dto.request.PlanParticipantRequest;
import com.icesi.model.AccessAccount;
import com.icesi.model.PlanParticipant;
import com.icesi.model.SavingsPlan;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;

@DisplayName("M6: contrato y mapeo de participantes")
class PlanParticipantMapperTest {
    private final PlanParticipantMapper mapper = Mappers.getMapper(PlanParticipantMapper.class);
    @Test
    @DisplayName("CA-10: solo recibe meta y no inventa relaciones desde el correo")
    void input() {
        var entity =
            mapper.dtoToEntity(new PlanParticipantRequest("laura@icesi.edu.co", new BigDecimal("50000.00")));
        assertEquals(new BigDecimal("50000.00"), entity.getIndividualGoal());
        assertNull(entity.getId());
        assertNull(entity.getPlan());
        assertNull(entity.getAccessAccount());
        assertNull(entity.getStatus());
        assertNotNull(entity.getContributions());
        assertTrue(entity.getContributions().isEmpty());
    }
    @ParameterizedTest
    @ValueSource(strings = {"invited", "accepted", "rejected", "withdrawn"})
    @DisplayName("CA-13: respuesta mínima con nombre y padre, sin correo ni cuenta completa")
    void output(String status) {
        var entity = PlanParticipant.builder()
                         .id(3L)
                         .plan(SavingsPlan.builder().id(10L).build())
                         .accessAccount(AccessAccount.builder().id(2L).fullName("Laura").build())
                         .status(status)
                         .individualGoal(new BigDecimal("50000.00"))
                         .build();
        var dto = mapper.entityToDto(entity);
        assertEquals(3L, dto.id());
        assertEquals(10L, dto.planId());
        assertEquals("Laura", dto.participantName());
        assertEquals(status, dto.status());
        assertEquals(new BigDecimal("50000.00"), dto.individualGoal());
    }
    @Test
    @DisplayName("CA-13: permite quitar la meta con null y valida correo del destinatario")
    void optionalGoalAndEmail() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validate(new ParticipantGoalRequest(null)).isEmpty());
            assertTrue(validator.validate(new PlanParticipantRequest("laura@icesi.edu.co", null)).isEmpty());
            assertFalse(validator.validate(new PlanParticipantRequest("correo-inválido", null)).isEmpty());
            assertFalse(validator.validate(new PlanParticipantRequest(" ", null)).isEmpty());
            assertFalse(validator.validate(new PlanParticipantRequest(null, null)).isEmpty());
        }
    }
    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1.001", "1000000000000"})
    @DisplayName("CA-13: rechaza metas individuales no positivas o fuera de precisión")
    void invalidGoal(String amount) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertFalse(validator.validate(new ParticipantGoalRequest(new BigDecimal(amount))).isEmpty());
            assertFalse(
                validator.validate(new PlanParticipantRequest("laura@icesi.edu.co", new BigDecimal(amount)))
                    .isEmpty());
        }
    }
    @Test
    @DisplayName("El mapeo conserva nulos sin relaciones artificiales")
    void nullMapping() {
        assertNull(mapper.entityToDto(null));
        assertNull(mapper.dtoToEntity(null));
        var dto = mapper.entityToDto(new PlanParticipant());
        assertNull(dto.planId());
        assertNull(dto.participantName());
        assertNull(dto.individualGoal());
    }
}
