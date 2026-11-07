package com.icesi.dto.response;

import java.math.BigDecimal;

public record PlanParticipantResponse(
    Long id, Long planId, String participantName, String status, BigDecimal individualGoal) {}
