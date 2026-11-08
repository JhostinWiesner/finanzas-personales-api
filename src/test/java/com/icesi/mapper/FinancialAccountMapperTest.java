package com.icesi.mapper;

import com.icesi.dto.request.FinancialAccountRequest;
import com.icesi.dto.request.FinancialAccountUpdateRequest;
import com.icesi.dto.response.FinancialAccountResponse;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests para FinancialAccountMapper")
class FinancialAccountMapperTest {

    private static FinancialAccountMapper mapper;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        mapper = Mappers.getMapper(FinancialAccountMapper.class);
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("CA-16: entityToDto aplana el tipo de cuenta (id y nombre)")
    void entityToDtoFlattensType() {
        FinancialAccount account = FinancialAccount.builder().id(11L).name("Ahorros")
                .initialBalance(new BigDecimal("1000.00")).status('A')
                .financialAccountType(FinancialAccountType.builder().id(2L).name("Cuenta Bancaria").build())
                .build();

        FinancialAccountResponse response = mapper.entityToDto(account);

        assertEquals(11L, response.id());
        assertEquals("Ahorros", response.name());
        assertEquals(0, new BigDecimal("1000.00").compareTo(response.initialBalance()));
        assertEquals('A', response.status());
        assertEquals(2L, response.accountTypeId());
        assertEquals("Cuenta Bancaria", response.accountTypeName());
    }

    @Test
    @DisplayName("CA-20 / RN-20: dtoToEntity del create deja el estado sin asignar (lo fija el servicio)")
    void createRequestLeavesStatusNull() {
        FinancialAccount entity = mapper.dtoToEntity(
                new FinancialAccountRequest(2L, "Nequi", new BigDecimal("500.00")));

        assertEquals("Nequi", entity.getName());
        assertEquals(0, new BigDecimal("500.00").compareTo(entity.getInitialBalance()));
        assertNull(entity.getStatus());
        assertNull(entity.getId());
        assertNull(entity.getFinancialAccountType());
        assertNull(entity.getAccessAccount());
    }

    @Test
    @DisplayName("CA-25: dtoToEntity del update convierte status String → Character")
    void updateRequestConvertsStatus() {
        FinancialAccount entity = mapper.dtoToEntity(new FinancialAccountUpdateRequest(2L, "Ahorros", "R"));

        assertEquals("Ahorros", entity.getName());
        assertEquals('R', entity.getStatus());
    }

    @Test
    @DisplayName("CA-26 / CA-62 / RN-06: el update nunca trae initialBalance a la entidad")
    void updateRequestHasNoInitialBalance() {
        FinancialAccount entity = mapper.dtoToEntity(new FinancialAccountUpdateRequest(2L, "Ahorros", "A"));

        assertNull(entity.getInitialBalance());
    }

    @Test
    @DisplayName("CA-22: el saldo inicial negativo, con 3 decimales o ausente no es válido")
    void initialBalanceValidation() {
        assertTrue(validator.validate(new FinancialAccountRequest(2L, "Ok", BigDecimal.ZERO)).isEmpty());
        assertFalse(validator.validate(new FinancialAccountRequest(2L, "Ok", new BigDecimal("-1"))).isEmpty());
        assertFalse(validator.validate(new FinancialAccountRequest(2L, "Ok", new BigDecimal("1.001"))).isEmpty());
        assertFalse(validator.validate(new FinancialAccountRequest(2L, "Ok", null)).isEmpty());
        assertFalse(validator.validate(new FinancialAccountRequest(null, "Ok", BigDecimal.ONE)).isEmpty());
        assertFalse(validator.validate(new FinancialAccountRequest(2L, " ", BigDecimal.ONE)).isEmpty());
    }

    @Test
    @DisplayName("CA-27: el estado del update debe ser A o R")
    void statusValidation() {
        assertTrue(validator.validate(new FinancialAccountUpdateRequest(2L, "Ok", "A")).isEmpty());
        assertFalse(validator.validate(new FinancialAccountUpdateRequest(2L, "Ok", "X")).isEmpty());
        assertFalse(validator.validate(new FinancialAccountUpdateRequest(2L, "Ok", "")).isEmpty());
    }
}
