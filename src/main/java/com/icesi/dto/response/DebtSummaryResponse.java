package com.icesi.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record DebtSummaryResponse(BigDecimal totalOwed, BigDecimal totalReceivable,
                                  List<UpcomingDebtResponse> overdueDebts,
                                  List<UpcomingDebtResponse> upcomingDebts) {}
