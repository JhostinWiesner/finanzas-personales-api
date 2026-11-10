package com.icesi.service.result;

import java.math.BigDecimal;

public record DebtBalance(Long debtId, BigDecimal totalAmount, BigDecimal paidAmount,
                          BigDecimal pendingAmount, Character status) {
}
