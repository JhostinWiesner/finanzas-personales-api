package com.icesi.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record PlanProgressResponse(Long planId, BigDecimal targetAmount, BigDecimal accumulatedAmount,
    BigDecimal percentage, BigDecimal remainingAmount, BigDecimal monthlyRequired,
    List<ParticipantProgressResponse> participants) {}
