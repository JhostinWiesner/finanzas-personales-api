package com.icesi.mapper;

import com.icesi.dto.request.DebtPaymentRequest;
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

@DisplayName("CA-13/14: contrato y mapeo de abonos")
class DebtPaymentMapperTest {
    private final DebtPaymentMapper mapper=Mappers.getMapper(DebtPaymentMapper.class);
    @Test @DisplayName("CA-13/14: conserva monto y fecha sin asignar identidad ni padre y aplana debtId")
    void mapping() {
        var entity=mapper.dtoToEntity(new DebtPaymentRequest(new BigDecimal("40000.00"),LocalDate.of(2026,11,1)));
        assertNull(entity.getId()); assertNull(entity.getDebt());
        assertEquals(new BigDecimal("40000.00"),entity.getAmount()); assertEquals(LocalDate.of(2026,11,1),entity.getDate());
        entity.setId(20L);entity.setDebt(Debt.builder().id(10L).build());
        var dto=mapper.entityToDto(entity);
        assertEquals(20L,dto.id());assertEquals(10L,dto.debtId());assertEquals(new BigDecimal("40000.00"),dto.amount());assertEquals(LocalDate.of(2026,11,1),dto.date());
    }
    @Test @DisplayName("CA-13: exige monto y fecha")
    void required() {
        try(var factory=Validation.buildDefaultValidatorFactory()) {assertEquals(2,factory.getValidator().validate(new DebtPaymentRequest(null,null)).size());}
    }
    @ParameterizedTest @ValueSource(strings={"0","-1","1.001","1000000000000"})
    @DisplayName("CA-13: rechaza montos inválidos")
    void invalidMoney(String amount) {
        try(var factory=Validation.buildDefaultValidatorFactory()) {assertFalse(factory.getValidator().validate(new DebtPaymentRequest(new BigDecimal(amount),LocalDate.now())).isEmpty());}
    }
}
