package com.icesi.mapper;

import static org.junit.jupiter.api.Assertions.*;

import com.icesi.dto.request.PlanContributionRequest;
import com.icesi.model.*;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;

@DisplayName("M6: contrato y mapeo de aportes")
class PlanContributionMapperTest {
    private final PlanContributionMapper mapper = Mappers.getMapper(PlanContributionMapper.class);
    private PlanContributionRequest request(Long accountId, String amount) {
        return new PlanContributionRequest(accountId, new BigDecimal(amount), LocalDate.of(2026, 11, 4));
    }
    @Test
    @DisplayName("CA-15: recibe datos editables sin asignar autor, cuenta ni estado")
    void input() {
        var entity = mapper.dtoToEntity(request(10L, "20000.00"));
        assertEquals(new BigDecimal("20000.00"), entity.getAmount());
        assertEquals(LocalDate.of(2026, 11, 4), entity.getDate());
        assertNull(entity.getId());
        assertNull(entity.getPlanParticipant());
        assertNull(entity.getFinancialAccount());
        assertNull(entity.getStatus());
    }
    @ParameterizedTest
    @ValueSource(chars = {'A', 'R'})
    @DisplayName("CA-19: aplana plan y autor y no publica la cuenta financiera")
    void output(char status) {
        var entity = mapper.dtoToEntity(request(10L, "20000.00"));
        entity.setId(5L);
        entity.setStatus(status);
        entity.setPlanParticipant(PlanParticipant.builder()
                .id(3L)
                .plan(SavingsPlan.builder().id(10L).build())
                .accessAccount(AccessAccount.builder().fullName("Laura").build())
                .build());
        entity.setFinancialAccount(FinancialAccount.builder().id(50L).build());
        var dto = mapper.entityToDto(entity);
        assertEquals(5L, dto.id());
        assertEquals(10L, dto.planId());
        assertEquals(3L, dto.participantId());
        assertEquals("Laura", dto.participantName());
        assertEquals(String.valueOf(status), dto.status());
        assertEquals(entity.getAmount(), dto.amount());
        assertEquals(entity.getDate(), dto.date());
        assertEquals(7, dto.getClass().getRecordComponents().length);
    }
    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1.001", "1000000000000"})
    @DisplayName("CA-15: rechaza montos no positivos o fuera de precisión")
    void invalidAmount(String amount) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertFalse(factory.getValidator().validate(request(10L, amount)).isEmpty());
        }
    }
    @Test
    @DisplayName("CA-15: exige cuenta positiva, monto y fecha")
    void required() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertEquals(3,
                validator.validate(new PlanContributionRequest(null, null, null))
                    .stream()
                    .map(v -> v.getPropertyPath().toString())
                    .distinct()
                    .count());
            assertFalse(validator.validate(request(0L, "1")).isEmpty());
            assertFalse(validator.validate(request(-1L, "1")).isEmpty());
            assertTrue(validator.validate(request(10L, "999999999999.99")).isEmpty());
        }
    }
    @Test
    @DisplayName("El mapeo conserva nulos sin relaciones artificiales")
    void nullMapping() {
        assertNull(mapper.entityToDto(null));
        assertNull(mapper.dtoToEntity(null));
        var dto = mapper.entityToDto(new PlanContribution());
        assertNull(dto.planId());
        assertNull(dto.participantId());
        assertNull(dto.participantName());
        assertNull(dto.status());
    }
}
