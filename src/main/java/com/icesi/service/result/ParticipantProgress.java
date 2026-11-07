package com.icesi.service.result;
import java.math.BigDecimal;
public record ParticipantProgress(Long participantId, BigDecimal individualGoal, BigDecimal accumulatedAmount, BigDecimal percentage) {}
