package com.icesi.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringTransactionResponse(
        Long id,
        String name,
        String description,
        BigDecimal amount,
        String frequency,
        LocalDate cutoffDate,
        LocalDate nextDate,
        Character status,
        Long financialAccountId,
        String financialAccountName,
        Long categoryId,
        String categoryName,
        Character categoryType
) {
}
