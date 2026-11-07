package com.icesi.repository.projection;
import java.math.BigDecimal;
public interface ParticipantContributionTotal {
    Long getParticipantId();
    BigDecimal getTotal();
}
