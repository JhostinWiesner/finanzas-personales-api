package com.icesi.dto.response;

public record PlanInvitationResponse(
    Long participantId, Long planId, String planName, String ownerName, String status) {}
