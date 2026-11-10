package com.icesi.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SavingsPlanResponse(Long id, String name, String description, BigDecimal targetAmount,
    LocalDate targetDate, String shared, String status, String ownerName) {}
