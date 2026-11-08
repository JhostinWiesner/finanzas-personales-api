package com.icesi.mapper;

import com.icesi.dto.request.AccountTypeRequest;
import com.icesi.dto.response.AccountTypeResponse;
import com.icesi.model.FinancialAccountType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tests para AccountTypeMapper")
class AccountTypeMapperTest {

    private static AccountTypeMapper mapper;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        mapper = Mappers.getMapper(AccountTypeMapper.class);
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("CA-01: entityToDto copia id y nombre")
    void entityToDto() {
        AccountTypeResponse response = mapper.entityToDto(
                FinancialAccountType.builder().id(3L).name("Efectivo").build());

        assertEquals(3L, response.id());
        assertEquals("Efectivo", response.name());
    }

    @Test
    @DisplayName("CA-06: dtoToEntity copia el nombre e ignora id y cuentas")
    void dtoToEntity() {
        FinancialAccountType entity = mapper.dtoToEntity(new AccountTypeRequest("Cripto"));

        assertEquals("Cripto", entity.getName());
        assertNull(entity.getId());
        assertTrue(entity.getFinancialAccounts().isEmpty());
    }

    @Test
    @DisplayName("CA-07: el nombre en blanco o de más de 50 caracteres no es válido")
    void nameValidation() {
        assertTrue(validator.validate(new AccountTypeRequest("Válido")).isEmpty());
        assertFalse(validator.validate(new AccountTypeRequest("  ")).isEmpty());
        assertFalse(validator.validate(new AccountTypeRequest("x".repeat(51))).isEmpty());
        assertTrue(validator.validate(new AccountTypeRequest("x".repeat(50))).isEmpty());
    }
}
