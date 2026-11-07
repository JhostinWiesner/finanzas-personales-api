package com.icesi.mapper;

import com.icesi.dto.request.DebtRequest;
import com.icesi.model.Debt;
import jakarta.validation.Validation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CA-05/06/20: contrato y mapeo de deudas")
class DebtMapperTest {
    private final DebtMapper mapper = Mappers.getMapper(DebtMapper.class);
    private DebtRequest request(String type, String amount) {
        return new DebtRequest("Librería", type, new BigDecimal(amount), LocalDate.of(2026,11,1), LocalDate.of(2026,11,30), "Libros");
    }
    @ParameterizedTest @ValueSource(strings={"D","A"})
    @DisplayName("CA-05: convierte tipo y conserva campos editables sin asignar identidad ni propietario")
    void input(String type) {
        var entity=mapper.dtoToEntity(request(type,"100000.00"));
        assertEquals(type.charAt(0),entity.getType());
        assertEquals("Librería",entity.getCounterparty());
        assertEquals(new BigDecimal("100000.00"),entity.getTotalAmount());
        assertEquals(LocalDate.of(2026,11,1),entity.getOriginDate());
        assertEquals(LocalDate.of(2026,11,30),entity.getDueDate());
        assertEquals("Libros",entity.getDescription());
        assertNull(entity.getId()); assertNull(entity.getAccessAccount()); assertNull(entity.getStatus());
        assertNotNull(entity.getPayments()); assertTrue(entity.getPayments().isEmpty());
    }
    @ParameterizedTest @ValueSource(chars={'P','C'})
    @DisplayName("CA-02/20: expone códigos String y campos de respuesta sin relaciones")
    void output(char status) {
        var entity=mapper.dtoToEntity(request("D","100000.00")); entity.setId(10L); entity.setStatus(status);
        var dto=mapper.entityToDto(entity);
        assertEquals(10L,dto.id()); assertEquals("D",dto.type()); assertEquals(String.valueOf(status),dto.status());
        assertEquals("Librería",dto.counterparty()); assertEquals("Libros",dto.description());
        assertEquals(new BigDecimal("100000.00"),dto.totalAmount());
        assertEquals(LocalDate.of(2026,11,1),dto.originDate()); assertEquals(LocalDate.of(2026,11,30),dto.dueDate());
    }
    @ParameterizedTest @ValueSource(strings={"0","-1","1.001","1000000000000"})
    @DisplayName("CA-06: rechaza montos inválidos sin redondearlos")
    void invalidMoney(String amount) {
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            assertTrue(factory.getValidator().validate(request("D",amount)).stream().anyMatch(v->v.getPropertyPath().toString().equals("totalAmount")));
        }
    }
    @ParameterizedTest @ValueSource(strings={"","DA","X","d"})
    @DisplayName("CA-06: rechaza códigos de tipo inválidos")
    void invalidType(String type) {
        try(var factory=Validation.buildDefaultValidatorFactory()) { assertFalse(factory.getValidator().validate(request(type,"1")).isEmpty()); }
    }
    @Test @DisplayName("CA-06: exige campos obligatorios y limita textos")
    void required() {
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            var validator=factory.getValidator();
            assertEquals(5,validator.validate(new DebtRequest(null,null,null,null,null,null)).stream().map(v->v.getPropertyPath().toString()).distinct().count());
            assertEquals(2,validator.validate(new DebtRequest("x".repeat(151),"D",BigDecimal.ONE,LocalDate.now(),LocalDate.now(),"x".repeat(256))).size());
            assertTrue(validator.validate(request("D","999999999999.99")).isEmpty());
        }
    }
}
