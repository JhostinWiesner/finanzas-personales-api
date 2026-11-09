package com.icesi.mapper;

import com.icesi.dto.response.AccountBalanceResponse;
import com.icesi.dto.response.ConsolidatedBalanceResponse;
import com.icesi.service.result.AccountBalance;
import com.icesi.service.result.ConsolidatedBalance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Mapper de saldos: records de servicio a responses")
class BalanceMapperTest {

    private final BalanceMapper mapper = Mappers.getMapper(BalanceMapper.class);

    @Test
    @DisplayName("CA-01: el consolidado conserva el total y los cinco campos de cada cuenta, en orden")
    void mapsConsolidatedBalance() {
        ConsolidatedBalance consolidated = new ConsolidatedBalance(new BigDecimal("380000.00"), List.of(
                new AccountBalance(11L, new BigDecimal("100000.00"), new BigDecimal("50000.00"),
                        new BigDecimal("20000.00"), new BigDecimal("130000.00")),
                new AccountBalance(12L, new BigDecimal("250000.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.00"), new BigDecimal("250000.00"))));

        ConsolidatedBalanceResponse response = mapper.toResponse(consolidated);

        assertEquals(new BigDecimal("380000.00"), response.totalBalance());
        assertEquals(2, response.accounts().size());
        AccountBalanceResponse first = response.accounts().get(0);
        assertEquals(11L, first.accountId());
        assertEquals(new BigDecimal("100000.00"), first.initialBalance());
        assertEquals(new BigDecimal("50000.00"), first.transactionsNet());
        assertEquals(new BigDecimal("20000.00"), first.activeContributions());
        assertEquals(new BigDecimal("130000.00"), first.currentBalance());
        assertEquals(12L, response.accounts().get(1).accountId());
    }

    @Test
    @DisplayName("CA-03: sin cuentas el response trae total 0.00 y la lista vacía")
    void mapsEmptyConsolidatedBalance() {
        ConsolidatedBalanceResponse response = mapper.toResponse(
                new ConsolidatedBalance(new BigDecimal("0.00"), List.of()));

        assertEquals(new BigDecimal("0.00"), response.totalBalance());
        assertTrue(response.accounts().isEmpty());
    }
}
