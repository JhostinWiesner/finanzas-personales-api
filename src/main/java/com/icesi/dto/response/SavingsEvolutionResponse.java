package com.icesi.dto.response;

import java.util.List;

public record SavingsEvolutionResponse(Integer year, List<MonthlySavingsResponse> months) {
}
