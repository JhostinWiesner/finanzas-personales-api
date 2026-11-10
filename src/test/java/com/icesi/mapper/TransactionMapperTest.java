package com.icesi.mapper;

import com.icesi.dto.request.ConfirmRecurringRequest;
import com.icesi.dto.request.TransactionRequest;
import com.icesi.dto.response.TransactionResponse;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.RecurringTransaction;
import com.icesi.model.Transaction;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests para TransactionMapper")
class TransactionMapperTest {

    private static final LocalDate DATE = LocalDate.of(2026, 10, 5);

    private static TransactionMapper mapper;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        mapper = Mappers.getMapper(TransactionMapper.class);
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("CA-03: entityToDto aplana cuenta, categoría y referencia al recurrente")
    void entityToDtoFlattensRelations() {
        Transaction transaction = buildTransaction();

        TransactionResponse response = mapper.entityToDto(transaction);

        assertEquals(7L, response.id());
        assertEquals(0, new BigDecimal("30000.50").compareTo(response.amount()));
        assertEquals(DATE, response.date());
        assertEquals("Almuerzo", response.description());
        assertEquals("soporte.png", response.receiptImage());
        assertEquals(10L, response.financialAccountId());
        assertEquals("Cuenta principal", response.financialAccountName());
        assertEquals(20L, response.categoryId());
        assertEquals("Alimentación", response.categoryName());
        assertEquals('G', response.categoryType());
        assertEquals(40L, response.recurringTransactionId());
    }

    @Test
    @DisplayName("entityToDto deja recurringTransactionId en null cuando el movimiento no viene de un recurrente")
    void entityToDtoWithoutRecurring() {
        Transaction transaction = buildTransaction();
        transaction.setRecurringTransaction(null);

        TransactionResponse response = mapper.entityToDto(transaction);

        assertNull(response.recurringTransactionId());
    }

    @Test
    @DisplayName("RN-02 / RN-17: dtoToEntity de TransactionRequest copia los campos y no toma id, cuenta, categoría ni recurrente")
    void dtoToEntityFromTransactionRequestIgnoresRelations() {
        TransactionRequest request = new TransactionRequest(10L, 20L, new BigDecimal("30000.50"),
                DATE, "Almuerzo", "soporte.png");

        Transaction entity = mapper.dtoToEntity(request);

        assertNull(entity.getId());
        assertNull(entity.getFinancialAccount());
        assertNull(entity.getCategory());
        assertNull(entity.getRecurringTransaction());
        assertEquals(0, new BigDecimal("30000.50").compareTo(entity.getAmount()));
        assertEquals(DATE, entity.getDate());
        assertEquals("Almuerzo", entity.getDescription());
        assertEquals("soporte.png", entity.getReceiptImage());
    }

    @Test
    @DisplayName("RN-08: dtoToEntity de ConfirmRecurringRequest copia monto, fecha y descripción; occurrence no pasa a la entidad")
    void dtoToEntityFromConfirmRequestIgnoresOccurrence() {
        ConfirmRecurringRequest request = new ConfirmRecurringRequest(new BigDecimal("99000.00"),
                DATE, LocalDate.of(2026, 10, 1), null, null);

        Transaction entity = mapper.dtoToEntity(request);

        assertNull(entity.getId());
        assertNull(entity.getFinancialAccount());
        assertNull(entity.getCategory());
        assertNull(entity.getRecurringTransaction());
        assertEquals(0, new BigDecimal("99000.00").compareTo(entity.getAmount()));
        assertEquals(DATE, entity.getDate());
        assertNull(entity.getDescription());
    }

    @Test
    @DisplayName("CA-43: ConfirmRecurringRequest sin ocurrencia o con monto no positivo tiene violaciones de validación")
    void confirmRequestValidation() {
        ConfirmRecurringRequest invalid = new ConfirmRecurringRequest(BigDecimal.ZERO, DATE, null, null, null);

        Set<ConstraintViolation<ConfirmRecurringRequest>> violations = validator.validate(invalid);

        assertEquals(2, violations.size());
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().equals("La ocurrencia es obligatoria.")));
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().equals("El monto debe ser mayor que cero.")));
    }

    @Test
    @DisplayName("CA-03: TransactionRequest válido no tiene violaciones")
    void transactionRequestValid() {
        TransactionRequest request = new TransactionRequest(10L, 20L, new BigDecimal("1000.00"),
                DATE, null, null);

        assertFalse(validator.validate(request).iterator().hasNext());
    }

    private Transaction buildTransaction() {
        return Transaction.builder()
                .id(7L)
                .financialAccount(FinancialAccount.builder().id(10L).name("Cuenta principal").build())
                .category(Category.builder().id(20L).name("Alimentación").type('G').build())
                .recurringTransaction(RecurringTransaction.builder().id(40L).build())
                .amount(new BigDecimal("30000.50"))
                .date(DATE)
                .description("Almuerzo")
                .receiptImage("soporte.png")
                .build();
    }
}
