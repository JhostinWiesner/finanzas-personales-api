package com.icesi.mapper;

import com.icesi.dto.request.BudgetRequest;
import com.icesi.dto.request.BudgetSuggestionItemRequest;
import com.icesi.dto.request.BudgetUpdateRequest;
import com.icesi.dto.request.ConfirmBudgetSuggestionRequest;
import com.icesi.dto.response.BudgetResponse;
import com.icesi.model.AccessAccount;
import com.icesi.model.Budget;
import com.icesi.model.Category;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests para BudgetMapper")
class BudgetMapperTest {

    private static BudgetMapper mapper;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        mapper = Mappers.getMapper(BudgetMapper.class);
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("CA-01: entityToDto aplana el id y el nombre de la categoría")
    void entityToDtoFlattensCategory() {
        Budget budget = Budget.builder()
                .id(5L)
                .accessAccount(AccessAccount.builder().id(1L).build())
                .category(Category.builder().id(20L).name("Alimentación").type('G').build())
                .month(10)
                .year(2026)
                .capAmount(new BigDecimal("400000.00"))
                .build();

        BudgetResponse response = mapper.entityToDto(budget);

        assertEquals(5L, response.id());
        assertEquals(20L, response.categoryId());
        assertEquals("Alimentación", response.categoryName());
        assertEquals(10, response.month());
        assertEquals(2026, response.year());
        assertEquals(0, new BigDecimal("400000.00").compareTo(response.capAmount()));
    }

    @Test
    @DisplayName("RN-02: dtoToEntity de BudgetRequest copia mes, año y tope; no toma id, propietario ni categoría")
    void dtoToEntityFromRequestIgnoresRelations() {
        BudgetRequest request = new BudgetRequest(20L, 11, 2026, new BigDecimal("350000.00"));

        Budget entity = mapper.dtoToEntity(request);

        assertNull(entity.getId());
        assertNull(entity.getAccessAccount());
        assertNull(entity.getCategory());
        assertEquals(11, entity.getMonth());
        assertEquals(2026, entity.getYear());
        assertEquals(0, new BigDecimal("350000.00").compareTo(entity.getCapAmount()));
    }

    @Test
    @DisplayName("RN-13 / CA-37: dtoToEntity de BudgetUpdateRequest solo copia el tope")
    void dtoToEntityFromUpdateRequestOnlyCopiesCap() {
        BudgetUpdateRequest request = new BudgetUpdateRequest(new BigDecimal("500000.00"));

        Budget entity = mapper.dtoToEntity(request);

        assertNull(entity.getId());
        assertNull(entity.getAccessAccount());
        assertNull(entity.getCategory());
        assertNull(entity.getMonth());
        assertNull(entity.getYear());
        assertEquals(0, new BigDecimal("500000.00").compareTo(entity.getCapAmount()));
    }

    @Test
    @DisplayName("CA-09: BudgetRequest válido no tiene violaciones")
    void budgetRequestValid() {
        BudgetRequest request = new BudgetRequest(20L, 11, 2026, new BigDecimal("350000.00"));

        assertFalse(validator.validate(request).iterator().hasNext());
    }

    @Test
    @DisplayName("RN-14 / RN-15: BudgetRequest sin datos obligatorios reporta cada campo")
    void budgetRequestMissingFields() {
        BudgetRequest request = new BudgetRequest(null, null, null, null);

        Set<ConstraintViolation<BudgetRequest>> violations = validator.validate(request);

        assertEquals(4, violations.size());
        assertTrue(hasMessage(violations, "La categoría es obligatoria."));
        assertTrue(hasMessage(violations, "El mes es obligatorio."));
        assertTrue(hasMessage(violations, "El año es obligatorio."));
        assertTrue(hasMessage(violations, "El tope es obligatorio."));
    }

    @Test
    @DisplayName("RN-14: mes fuera de 1 a 12 y año de más o menos de 4 dígitos son inválidos")
    void budgetRequestInvalidPeriod() {
        assertTrue(hasMessage(validator.validate(new BudgetRequest(20L, 0, 2026, BigDecimal.TEN)),
                "El mes debe estar entre 1 y 12."));
        assertTrue(hasMessage(validator.validate(new BudgetRequest(20L, 13, 2026, BigDecimal.TEN)),
                "El mes debe estar entre 1 y 12."));
        assertTrue(hasMessage(validator.validate(new BudgetRequest(20L, 5, 999, BigDecimal.TEN)),
                "El año debe tener 4 dígitos."));
        assertTrue(hasMessage(validator.validate(new BudgetRequest(20L, 5, 10000, BigDecimal.TEN)),
                "El año debe tener 4 dígitos."));
    }

    @Test
    @DisplayName("RN-06: el tope cero o negativo es inválido y admite máximo 2 decimales")
    void capAmountValidation() {
        assertTrue(hasMessage(validator.validate(new BudgetUpdateRequest(BigDecimal.ZERO)),
                "El tope debe ser mayor que cero."));
        assertTrue(hasMessage(validator.validate(new BudgetUpdateRequest(new BigDecimal("-1"))),
                "El tope debe ser mayor que cero."));
        assertTrue(hasMessage(validator.validate(new BudgetUpdateRequest(new BigDecimal("10.123"))),
                "El tope admite máximo 2 decimales."));
        assertFalse(validator.validate(new BudgetUpdateRequest(new BigDecimal("10.12"))).iterator().hasNext());
    }

    @Test
    @DisplayName("CA-30: ConfirmBudgetSuggestionRequest exige mes, año y al menos un presupuesto")
    void confirmRequestRequiresPeriodAndItems() {
        ConfirmBudgetSuggestionRequest request = new ConfirmBudgetSuggestionRequest(null, null, List.of());

        Set<ConstraintViolation<ConfirmBudgetSuggestionRequest>> violations = validator.validate(request);

        assertEquals(3, violations.size());
        assertTrue(hasMessage(violations, "El mes es obligatorio."));
        assertTrue(hasMessage(violations, "El año es obligatorio."));
        assertTrue(hasMessage(violations, "Debe enviar al menos un presupuesto."));
    }

    @Test
    @DisplayName("RN-06: ConfirmBudgetSuggestionRequest valida cada elemento de la lista")
    void confirmRequestValidatesItems() {
        ConfirmBudgetSuggestionRequest request = new ConfirmBudgetSuggestionRequest(11, 2026,
                List.of(new BudgetSuggestionItemRequest(null, BigDecimal.ZERO)));

        Set<ConstraintViolation<ConfirmBudgetSuggestionRequest>> violations = validator.validate(request);

        assertEquals(2, violations.size());
        assertTrue(hasMessage(violations, "La categoría es obligatoria."));
        assertTrue(hasMessage(violations, "El tope debe ser mayor que cero."));
    }

    @Test
    @DisplayName("CA-31: ConfirmBudgetSuggestionRequest válido no tiene violaciones")
    void confirmRequestValid() {
        ConfirmBudgetSuggestionRequest request = new ConfirmBudgetSuggestionRequest(11, 2026,
                List.of(new BudgetSuggestionItemRequest(20L, new BigDecimal("400000.00"))));

        assertFalse(validator.validate(request).iterator().hasNext());
    }

    private <T> boolean hasMessage(Set<ConstraintViolation<T>> violations, String message) {
        return violations.stream().anyMatch(violation -> violation.getMessage().equals(message));
    }
}
