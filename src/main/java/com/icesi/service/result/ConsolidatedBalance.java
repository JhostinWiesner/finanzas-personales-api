package com.icesi.service.result;

import java.math.BigDecimal;
import java.util.List;

/** Saldo consolidado de un usuario: el total y el saldo de cada cuenta activa (RF11). */
public record ConsolidatedBalance(BigDecimal totalBalance, List<AccountBalance> accounts) {
}
