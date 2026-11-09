package com.icesi.service.result;

import java.math.BigDecimal;
import java.util.List;

public record DebtSummary(BigDecimal totalOwed, BigDecimal totalReceivable,
                          List<UpcomingDebt> overdueDebts, List<UpcomingDebt> upcomingDebts) {}
