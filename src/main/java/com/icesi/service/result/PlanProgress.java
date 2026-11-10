package com.icesi.service.result;
import java.math.BigDecimal;
import java.util.List;
public record PlanProgress(Long planId, BigDecimal targetAmount, BigDecimal accumulatedAmount,
    BigDecimal percentage, BigDecimal remainingAmount, BigDecimal monthlyRequired,
    List<ParticipantProgress> participants) {}
