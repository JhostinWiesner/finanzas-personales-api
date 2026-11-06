package com.icesi.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DebtPaymentResponse(Long id, Long debtId, BigDecimal amount, LocalDate date) {
}
