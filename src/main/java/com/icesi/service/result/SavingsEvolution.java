package com.icesi.service.result;

import java.util.List;

public record SavingsEvolution(Integer year, List<MonthlySavings> months) {
}
