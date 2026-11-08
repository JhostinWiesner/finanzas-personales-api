package com.icesi.service.result;

import java.math.BigDecimal;

public record AccountBalance(Long accountId, BigDecimal initialBalance, BigDecimal transactionsNet,
                             BigDecimal activeContributions, BigDecimal currentBalance) {
}
