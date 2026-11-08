package com.icesi.dto.response;

import java.math.BigDecimal;

public record FinancialAccountResponse(Long id, String name, BigDecimal initialBalance, Character status,
                                       Long accountTypeId, String accountTypeName) {
}
