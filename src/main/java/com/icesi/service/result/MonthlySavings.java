package com.icesi.service.result;

import java.math.BigDecimal;

public record MonthlySavings(Integer month, BigDecimal contributed, BigDecimal accumulated) {
}
