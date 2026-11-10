package com.icesi.dto.response;

import java.math.BigDecimal;

public record ParticipantProgressResponse(
    Long participantId, String participantName, BigDecimal individualGoal, BigDecimal accumulatedAmount,
    BigDecimal percentage) {}
