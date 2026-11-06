package com.icesi.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DebtResponse(Long id, String counterparty, String type, BigDecimal totalAmount,
                           LocalDate originDate, LocalDate dueDate, String description, String status) {
}
