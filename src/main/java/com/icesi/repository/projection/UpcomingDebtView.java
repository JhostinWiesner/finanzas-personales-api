package com.icesi.repository.projection;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface UpcomingDebtView {

    Long getDebtId();

    String getCounterparty();

    Character getType();

    LocalDate getDueDate();

    BigDecimal getPendingAmount();
}
