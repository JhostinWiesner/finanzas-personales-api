package com.icesi.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpcomingDebtResponse(Long debtId, String counterparty, Character type, LocalDate dueDate,
                                   BigDecimal pendingAmount) {
}
