package com.icesi.dto.response;

import java.math.BigDecimal;

public record AccountBalanceResponse(Long accountId, BigDecimal initialBalance, BigDecimal transactionsNet,
                                     BigDecimal activeContributions, BigDecimal currentBalance) {
}
