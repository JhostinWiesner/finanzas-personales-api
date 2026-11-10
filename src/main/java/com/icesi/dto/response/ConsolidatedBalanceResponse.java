package com.icesi.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record ConsolidatedBalanceResponse(BigDecimal totalBalance, List<AccountBalanceResponse> accounts) {
}
