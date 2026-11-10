package com.icesi.mapper;

import com.icesi.dto.request.RecurringTransactionRequest;
import com.icesi.dto.request.RecurringTransactionUpdateRequest;
import com.icesi.dto.response.RecurringTransactionResponse;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.RecurringTransaction;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests para RecurringTransactionMapper")
class RecurringTransactionMapperTest {

    private static final LocalDate CUTOFF = LocalDate.of(2026, 10, 1);
    private static final LocalDate NEXT = LocalDate.of(2026, 11, 1);

    private static RecurringTransactionMapper mapper;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        mapper = Mappers.getMapper(RecurringTransactionMapper.class);
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("CA-21: entityToDto aplana cuenta y categoría y convierte el estado a Character")
    void entityToDtoFlattensAccountAndCategory() {
        RecurringTransaction recurring = buildRecurring();

        RecurringTransactionResponse response = mapper.entityToDto(recurring);

        assertEquals(40L, response.id());
        assertEquals("Membresía gimnasio", response.name());
        assertEquals("Plantilla gimnasio", response.description());
        assertEquals(0, new BigDecimal("99000.00").compareTo(response.amount()));
        assertEquals("M", response.frequency());
        assertEquals(CUTOFF, response.cutoffDate());
        assertEquals(NEXT, response.nextDate());
        assertEquals('A', response.status());
        assertEquals(10L, response.financialAccountId());
        assertEquals("Cuenta principal", response.financialAccountName());
        assertEquals(20L, response.categoryId());
        assertEquals("Gimnasio", response.categoryName());
        assertEquals('G', response.categoryType());
    }

    @Test
    @DisplayName("RN-18: dtoToEntity de RecurringTransactionRequest no toma estado, id, relaciones ni movimientos")
    void dtoToEntityFromRequestIgnoresStatusAndRelations() {
        RecurringTransactionRequest request = new RecurringTransactionRequest(10L, 20L, "Membresía gimnasio",
                "Plantilla gimnasio", new BigDecimal("99000.00"), "M", CUTOFF, NEXT);

        RecurringTransaction entity = mapper.dtoToEntity(request);

        assertNull(entity.getId());
        assertNull(entity.getFinancialAccount());
        assertNull(entity.getCategory());
        assertNull(entity.getStatus());
        assertTrue(entity.getTransactions().isEmpty());
        assertEquals("Membresía gimnasio", entity.getName());
        assertEquals("M", entity.getFrequency());
        assertEquals(NEXT, entity.getNextDate());
    }

    @Test
    @DisplayName("CA-26: dtoToEntity de RecurringTransactionUpdateRequest convierte el estado de String a Character")
    void dtoToEntityFromUpdateConvertsStatus() {
        RecurringTransactionUpdateRequest request = new RecurringTransactionUpdateRequest(10L, 20L,
                "Membresía gimnasio", null, new BigDecimal("99000.00"), "M", CUTOFF, NEXT, "B");

        RecurringTransaction entity = mapper.dtoToEntity(request);

        assertEquals('B', entity.getStatus());
        assertNull(entity.getId());
        assertNull(entity.getFinancialAccount());
        assertNull(entity.getCategory());
        assertTrue(entity.getTransactions().isEmpty());
    }

    @Test
    @DisplayName("Validación: frecuencia desconocida y nombre vacío generan violaciones con mensaje en español")
    void requestValidationRejectsBadFrequencyAndBlankName() {
        RecurringTransactionRequest invalid = new RecurringTransactionRequest(10L, 20L, " ",
                null, new BigDecimal("99000.00"), "X", CUTOFF, NEXT);

        Set<ConstraintViolation<RecurringTransactionRequest>> violations = validator.validate(invalid);

        assertTrue(violations.stream().anyMatch(v -> v.getMessage().equals("El nombre es obligatorio.")));
        assertTrue(violations.stream().anyMatch(
                v -> v.getMessage().equals("La frecuencia debe ser S, Q, M, T, SM o A.")));
    }

    @Test
    @DisplayName("Validación: estado fuera de A, S, B genera violación en la actualización")
    void updateValidationRejectsUnknownStatus() {
        RecurringTransactionUpdateRequest invalid = new RecurringTransactionUpdateRequest(10L, 20L,
                "Membresía gimnasio", null, new BigDecimal("99000.00"), "M", CUTOFF, NEXT, "Z");

        Set<ConstraintViolation<RecurringTransactionUpdateRequest>> violations = validator.validate(invalid);

        assertEquals(1, violations.size());
        assertEquals("El estado debe ser A, S o B.", violations.iterator().next().getMessage());
    }

    private RecurringTransaction buildRecurring() {
        return RecurringTransaction.builder()
                .id(40L)
                .financialAccount(FinancialAccount.builder().id(10L).name("Cuenta principal").build())
                .category(Category.builder().id(20L).name("Gimnasio").type('G').build())
                .name("Membresía gimnasio")
                .description("Plantilla gimnasio")
                .amount(new BigDecimal("99000.00"))
                .frequency("M")
                .cutoffDate(CUTOFF)
                .nextDate(NEXT)
                .status('A')
                .build();
    }
}
