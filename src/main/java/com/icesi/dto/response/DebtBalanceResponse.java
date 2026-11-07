package com.icesi.dto.response;

import java.math.BigDecimal;

public record DebtBalanceResponse(Long debtId, BigDecimal totalAmount, BigDecimal paidAmount,
                                  BigDecimal pendingAmount, String status) {
}
