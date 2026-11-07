package com.icesi.repository.projection;

import java.math.BigDecimal;

public interface DebtBalanceView {
    Long getDebtId();
    BigDecimal getTotalAmount();
    BigDecimal getPaidAmount();
    BigDecimal getPendingAmount();
    Character getStatus();
}
