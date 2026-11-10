package com.icesi.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PlanContributionResponse(Long id, Long planId, Long participantId, String participantName,
    BigDecimal amount, LocalDate date, String status) {}
