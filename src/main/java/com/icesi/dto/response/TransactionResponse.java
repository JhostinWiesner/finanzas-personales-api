package com.icesi.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionResponse(
        Long id,
        BigDecimal amount,
        LocalDate date,
        String description,
        String receiptImage,
        Long financialAccountId,
        String financialAccountName,
        Long categoryId,
        String categoryName,
        Character categoryType,
        Long recurringTransactionId
) {
}
