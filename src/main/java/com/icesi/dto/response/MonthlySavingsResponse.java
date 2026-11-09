package com.icesi.dto.response;

import java.math.BigDecimal;

public record MonthlySavingsResponse(Integer month, BigDecimal contributed, BigDecimal accumulated) {
}
