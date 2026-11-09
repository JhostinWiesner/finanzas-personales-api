package com.icesi.repository.projection;

import java.math.BigDecimal;

public interface DebtSummaryTotals {
    BigDecimal getTotalOwed();
    BigDecimal getTotalReceivable();
}
