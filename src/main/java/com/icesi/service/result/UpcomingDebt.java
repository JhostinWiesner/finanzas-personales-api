package com.icesi.service.result;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpcomingDebt(Long debtId, String counterparty, Character type, LocalDate dueDate,
                           BigDecimal pendingAmount) {
}
